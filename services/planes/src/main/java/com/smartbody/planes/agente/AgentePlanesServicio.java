package com.smartbody.planes.agente;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartbody.comun.error.ApiException;
import com.smartbody.planes.cliente.PerfilRemoto;
import com.smartbody.planes.dto.PlanNutricionalResponse;
import com.smartbody.planes.entity.AjustePlan;
import com.smartbody.planes.entity.EstadoAjuste;
import com.smartbody.planes.entity.Rutina;
import com.smartbody.planes.repository.AjustePlanRepository;
import com.smartbody.planes.repository.RutinaRepository;
import com.smartbody.planes.repository.SesionCompletadaRepository;
import com.smartbody.planes.service.NutricionService;
import com.smartbody.planes.service.VersionadorRutina;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Coordina al agente de planes con la API: procesa los informes y las recompensas que llegan de progreso,
 * aplica o rechaza los ajustes que el usuario decide, caduca las propuestas y revierte las semanas de descarga.
 * Con SMARTBODY_AGENTES_ENABLED=false no propone ni aplica nada.
 */
@Service
public class AgentePlanesServicio {

    private static final Logger log = LoggerFactory.getLogger(AgentePlanesServicio.class);
    private static final TypeReference<Map<String, Object>> MAPA = new TypeReference<>() {
    };

    private record Resultado(AjusteResponse respuesta, AjusteAplicado aviso) {
    }

    private final AgentePlanes agente;
    private final AjustePlanRepository ajustes;
    private final RutinaRepository rutinas;
    private final SesionCompletadaRepository sesiones;
    private final NutricionService nutricion;
    private final VersionadorRutina versionador;
    private final RegistroMensajesAgente registro;
    private final AgentePlanesMetricas metricas;
    private final ClienteAgentesProgreso progreso;
    private final TransactionTemplate tx;
    private final ObjectMapper json;
    private final int diasCaducidad;
    private final com.smartbody.planes.notificacion.AvisosPlanes avisos;
    private final boolean habilitado;

    public AgentePlanesServicio(AgentePlanes agente, AjustePlanRepository ajustes, RutinaRepository rutinas,
                                SesionCompletadaRepository sesiones, NutricionService nutricion,
                                VersionadorRutina versionador, RegistroMensajesAgente registro,
                                AgentePlanesMetricas metricas, ClienteAgentesProgreso progreso,
                                PlatformTransactionManager transacciones, ObjectMapper json,
                                @Value("${smartbody.agentes.enabled:true}") boolean habilitado,
                                @Value("${smartbody.agentes.dias-caducidad:7}") int diasCaducidad,
                                com.smartbody.planes.notificacion.AvisosPlanes avisos) {
        this.avisos = avisos;
        this.diasCaducidad = diasCaducidad;
        this.agente = agente;
        this.ajustes = ajustes;
        this.rutinas = rutinas;
        this.sesiones = sesiones;
        this.nutricion = nutricion;
        this.versionador = versionador;
        this.registro = registro;
        this.metricas = metricas;
        this.progreso = progreso;
        this.tx = new TransactionTemplate(transacciones);
        this.json = json;
        this.habilitado = habilitado;
    }

    /** Informe de progreso: el agente decide y, si hay un ajuste seguro, lo deja PROPUESTO. Idempotente. */
    public String procesarInforme(InformeRecibido informe) {
        if (!habilitado) {
            return "DESHABILITADO";
        }
        if (registro.yaRecibido(informe.mensajeId())) {
            return "DUPLICADO";
        }
        PercepcionPlanes percepcion = agente.percibir(informe.usuarioId()).conInforme(informe);
        agente.actuar(agente.decidir(percepcion));
        registro.registrarRecibido(informe.mensajeId(), "PROGRESO", "PLANES", "INFORME", informe);
        metricas.mensaje("INFORME", "RECIBIDO");
        return "RECIBIDO";
    }

    /** Recompensa de un ajuste a los 14 dias: el agente la aprende. Idempotente. */
    public String procesarRecompensa(RecompensaRecibida recompensa) {
        if (!habilitado) {
            return "DESHABILITADO";
        }
        if (registro.yaRecibido(recompensa.mensajeId())) {
            return "DUPLICADO";
        }
        agente.aprender(recompensa.usuarioId(), recompensa.recompensa(), String.valueOf(recompensa.ajusteId()));
        registro.registrarRecibido(recompensa.mensajeId(), "PROGRESO", "PLANES", "RECOMPENSA", recompensa);
        metricas.mensaje("RECOMPENSA", "RECIBIDO");
        return "RECIBIDO";
    }

    /** Sesiones completadas frente a las planificadas en la ventana (dias) para el agente de progreso. */
    public AdherenciaRespuesta adherencia(Long usuarioId, int dias) {
        LocalDate hoy = LocalDate.now();
        long completadas = sesiones.countByUsuarioIdAndFechaBetween(usuarioId, hoy.minusDays(dias - 1L), hoy);
        long planificadas = rutinas.findFirstByUsuarioIdAndActivaTrueOrderByGeneradaEnDesc(usuarioId)
                .map(r -> Math.round(r.getDiasPorSemana() * dias / 7.0))
                .orElse(0L);
        return new AdherenciaRespuesta(completadas, planificadas, sesiones.existsByUsuarioId(usuarioId));
    }

    /** Ajustes pendientes del usuario; antes marca como EXPIRADOS los que llevan mas de 7 dias. */
    public List<AjusteResponse> pendientes(Long usuarioId) {
        return tx.execute(estado -> {
            List<AjusteResponse> pendientes = new java.util.ArrayList<>();
            for (AjustePlan ajuste : ajustes.findByUsuarioIdAndEstadoOrderByCreadoEnDesc(usuarioId, EstadoAjuste.PROPUESTO)) {
                if (caducado(ajuste)) {
                    ajuste.resolver(EstadoAjuste.EXPIRADO, LocalDateTime.now());
                    metricas.ajuste(EstadoAjuste.EXPIRADO.name());
                } else {
                    pendientes.add(AjusteResponse.desde(ajuste));
                }
            }
            return pendientes;
        });
    }

    /** El usuario acepta: se crea la nueva version de la rutina o del plan y se avisa a progreso. */
    public AjusteResponse aceptar(Long usuarioId, Long ajusteId, PerfilRemoto perfil) {
        Resultado resultado = tx.execute(estado -> aplicar(usuarioId, ajusteId, perfil));
        metricas.ajuste(EstadoAjuste.ACEPTADO.name());
        avisos.avisar(usuarioId, "AJUSTE_APLICADO", "Tu plan se actualizó", "Aplicamos el cambio que aceptaste en tu plan.");
        try {
            progreso.enviarAjusteAplicado(resultado.aviso());
            registro.registrarEnviado(resultado.aviso().mensajeId(), "PLANES", "PROGRESO", "AJUSTE_APLICADO",
                    resultado.aviso());
            metricas.mensaje("AJUSTE_APLICADO", "ENVIADO");
        } catch (RuntimeException e) {
            // El ajuste ya esta aplicado: si progreso no responde, no se deshace. Queda registrado como FALLIDO.
            log.warn("No se pudo avisar a progreso del ajuste {}: {}", ajusteId, e.getMessage());
            registro.registrarFallido(resultado.aviso().mensajeId(), "PLANES", "PROGRESO", "AJUSTE_APLICADO",
                    resultado.aviso());
            metricas.mensaje("AJUSTE_APLICADO", "FALLIDO");
        }
        return resultado.respuesta();
    }

    /** El usuario rechaza: se registra recompensa 0 para que el agente aprenda a no repetir esa accion. */
    public AjusteResponse rechazar(Long usuarioId, Long ajusteId) {
        AjusteResponse respuesta = tx.execute(estado -> {
            AjustePlan ajuste = propioPendiente(usuarioId, ajusteId);
            ajuste.resolver(EstadoAjuste.RECHAZADO, LocalDateTime.now());
            return AjusteResponse.desde(ajuste);
        });
        agente.aprender(usuarioId, 0.0, String.valueOf(ajusteId));
        metricas.ajuste(EstadoAjuste.RECHAZADO.name());
        return respuesta;
    }

    /** Tarea horaria: caduca las propuestas que llevan mas de 7 dias sin respuesta. */
    public void expirarCaducados() {
        tx.executeWithoutResult(estado -> {
            for (AjustePlan ajuste : ajustes.findByEstadoAndCreadoEnBefore(EstadoAjuste.PROPUESTO,
                    LocalDateTime.now().minusDays(diasCaducidad))) {
                ajuste.resolver(EstadoAjuste.EXPIRADO, LocalDateTime.now());
                metricas.ajuste(EstadoAjuste.EXPIRADO.name());
            }
        });
    }

    /** Tarea horaria: al terminar la semana de descarga, reactiva la version de rutina que estaba antes. */
    public void revertirDescargas() {
        tx.executeWithoutResult(estado -> {
            for (AjustePlan ajuste : ajustes.findByAccionAndEstado(AccionAjuste.SEMANA_DESCARGA.name(),
                    EstadoAjuste.ACEPTADO)) {
                Map<String, Object> parametros = leer(ajuste.getParametros());
                if (Boolean.TRUE.equals(parametros.get("revertido"))) {
                    continue;
                }
                LocalDateTime revertirEn = LocalDateTime.parse(String.valueOf(parametros.get("revertirEn")));
                if (LocalDateTime.now().isBefore(revertirEn)) {
                    continue;
                }
                Long anterior = Long.valueOf(String.valueOf(parametros.get("rutinaAnteriorId")));
                rutinas.desactivarRutinasActivas(ajuste.getUsuarioId());
                rutinas.findByIdAndUsuarioId(anterior, ajuste.getUsuarioId()).ifPresent(r -> r.marcarActiva(true));
                parametros.put("revertido", true);
                ajuste.setParametros(aJson(parametros));
            }
        });
    }

    private Resultado aplicar(Long usuarioId, Long ajusteId, PerfilRemoto perfil) {
        AjustePlan ajuste = propioPendiente(usuarioId, ajusteId);
        if (caducado(ajuste)) {
            ajuste.resolver(EstadoAjuste.EXPIRADO, LocalDateTime.now());
            throw ApiException.conflicto("Este ajuste caducó. Te propondremos uno nuevo si lo necesitas.");
        }
        AccionAjuste accion = AccionAjuste.valueOf(ajuste.getAccion());
        ReglasAjuste.Contexto contexto = agente.contextoDe(usuarioId, perfil);
        if (ReglasAjuste.violacion(accion, contexto) != null) {
            // Los datos del usuario cambiaron desde la propuesta: ya no es seguro aplicarlo.
            ajuste.resolver(EstadoAjuste.EXPIRADO, LocalDateTime.now());
            throw ApiException.conflicto("Con tus datos actuales este ajuste ya no es seguro. Te propondremos otro si corresponde.");
        }

        Integer caloriasNuevas = null;
        Integer versionRutina = null;
        switch (accion) {
            case REDUCIR_CALORIAS, AUMENTAR_CALORIAS -> {
                caloriasNuevas = contexto.caloriasActuales() + ReglasAjuste.deltaCalorias(accion);
                PlanNutricionalResponse plan = nutricion.generarConCalorias(usuarioId, perfil, caloriasNuevas);
                ajuste.vincularPlan(plan.id());
            }
            case AUMENTAR_VOLUMEN, AGREGAR_CARDIO, SEMANA_DESCARGA -> {
                Rutina actual = rutinas.findFirstByUsuarioIdAndActivaTrueOrderByGeneradaEnDesc(usuarioId)
                        .orElseThrow(() -> ApiException.conflicto("Aún no tienes una rutina activa."));
                Rutina nueva = versionador.crearVersion(usuarioId, actual, accion, perfil.idsRestricciones());
                ajuste.vincularRutina(nueva.getId());
                versionRutina = nueva.getId().intValue();
                if (accion == AccionAjuste.SEMANA_DESCARGA) {
                    Map<String, Object> parametros = leer(ajuste.getParametros());
                    parametros.put("rutinaAnteriorId", actual.getId());
                    parametros.put("revertirEn", LocalDateTime.now().plusDays(ReglasAjuste.DIAS_DESCARGA).toString());
                    parametros.put("revertido", false);
                    ajuste.setParametros(aJson(parametros));
                }
            }
            default -> {
                // MANTENER: no cambia nada, solo se registra la aceptacion.
            }
        }

        ajuste.resolver(EstadoAjuste.ACEPTADO, LocalDateTime.now());
        AjusteAplicado aviso = new AjusteAplicado(UUID.randomUUID().toString(), usuarioId, ajusteId, accion.name(),
                caloriasNuevas, versionRutina, LocalDateTime.now());
        return new Resultado(AjusteResponse.desde(ajuste), aviso);
    }

    private AjustePlan propioPendiente(Long usuarioId, Long ajusteId) {
        AjustePlan ajuste = ajustes.findByIdAndUsuarioId(ajusteId, usuarioId)
                .orElseThrow(() -> ApiException.noEncontrado("No existe un ajuste con ese identificador."));
        if (ajuste.getEstado() != EstadoAjuste.PROPUESTO) {
            throw ApiException.conflicto("Este ajuste ya no está pendiente.");
        }
        return ajuste;
    }

    private boolean caducado(AjustePlan ajuste) {
        return ajuste.getCreadoEn().isBefore(LocalDateTime.now().minusDays(diasCaducidad));
    }

    private Map<String, Object> leer(String parametros) {
        if (parametros == null || parametros.isBlank()) {
            return new HashMap<>();
        }
        try {
            return new HashMap<>(json.readValue(parametros, MAPA));
        } catch (Exception e) {
            throw new IllegalStateException("Parametros de ajuste ilegibles", e);
        }
    }

    private String aJson(Object valor) {
        try {
            return json.writeValueAsString(valor);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo guardar el ajuste", e);
        }
    }
}
