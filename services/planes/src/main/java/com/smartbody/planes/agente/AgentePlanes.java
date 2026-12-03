package com.smartbody.planes.agente;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartbody.comun.agente.AgenteAdaptativo;
import com.smartbody.planes.cliente.PerfilCliente;
import com.smartbody.planes.cliente.PerfilRemoto;
import com.smartbody.planes.entity.AgenteMemoria;
import com.smartbody.planes.entity.AjustePlan;
import com.smartbody.planes.entity.EstadoAjuste;
import com.smartbody.planes.entity.Sexo;
import com.smartbody.planes.entity.TipoRestriccion;
import com.smartbody.planes.repository.AgenteMemoriaRepository;
import com.smartbody.planes.repository.AjustePlanRepository;
import com.smartbody.planes.repository.RestriccionRepository;
import com.smartbody.planes.service.NutricionService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;



/**
 * Agente de planes. Recibe el informe de progreso, elige un ajuste de rutina o de nutricion (con
 * aprendizaje epsilon-greedy sobre las recompensas que recibio) y lo guarda como PROPUESTO para que
 * el usuario lo acepte o lo rechace. Nunca aplica un cambio por su cuenta.
 */
@Component
public class AgentePlanes implements AgenteAdaptativo<PercepcionPlanes, DecisionPlanes> {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AgentePlanes.class);

    public static final String NOMBRE = "PLANES";
    static final String RAZON_SALUD = "Tienes una restricción de salud que requiere valoración médica. "
            + "No proponemos cambios automáticos: consulta a tu profesional de salud.";
    static final String RAZON_RECIENTE = "Ya te propusimos un ajuste en las últimas dos semanas. "
            + "Esperaremos a ver su efecto antes de sugerir otro.";
    static final String SIN_AJUSTE_SEGURO = "Con tus datos actuales no hay un ajuste seguro que proponer.";

    private final PerfilCliente perfiles;
    private final NutricionService nutricion;
    private final RestriccionRepository restricciones;
    private final AjustePlanRepository ajustes;
    private final AgenteMemoriaRepository memoria;
    private final AgentePlanesMetricas metricas;
    private final PoliticaAjuste politica;
    private final TransactionTemplate tx;
    private final ObjectMapper json;
    private final int diasEntreAjustes;
    private final com.smartbody.planes.notificacion.AvisosPlanes avisos;

    public AgentePlanes(PerfilCliente perfiles, NutricionService nutricion, RestriccionRepository restricciones,
                        AjustePlanRepository ajustes, AgenteMemoriaRepository memoria, AgentePlanesMetricas metricas,
                        PoliticaAjuste politica, PlatformTransactionManager transacciones, ObjectMapper json,
                        @Value("${smartbody.agentes.dias-entre-ajustes:14}") int diasEntreAjustes,
                        com.smartbody.planes.notificacion.AvisosPlanes avisos) {
        this.avisos = avisos;
        this.diasEntreAjustes = diasEntreAjustes;
        this.perfiles = perfiles;
        this.nutricion = nutricion;
        this.restricciones = restricciones;
        this.ajustes = ajustes;
        this.memoria = memoria;
        this.metricas = metricas;
        this.politica = politica;
        this.tx = new TransactionTemplate(transacciones);
        this.json = json;
    }

    /** Contexto del usuario y recompensas aprendidas. El informe se añade despues con conInforme. */
    @Override
    public PercepcionPlanes percibir(Long usuarioId) {
        PerfilRemoto perfil = perfiles.deUsuario(usuarioId);
        PerfilCliente.exigirCompleto(perfil);
        String objetivo = perfil.objetivo().codigo();
        Set<Long> ids = perfil.idsRestricciones();
        boolean saludRequiereValoracion = !ids.isEmpty() && restricciones.findAllById(ids).stream()
                .anyMatch(r -> r.getTipo() == TipoRestriccion.SALUD);
        boolean ajusteReciente = ajustes.existsByUsuarioIdAndCreadoEnAfter(usuarioId,
                LocalDateTime.now().minusDays(diasEntreAjustes));
        ReglasAjuste.Contexto contexto = new ReglasAjuste.Contexto(
                perfil.sexo() == Sexo.MASCULINO,
                nutricion.caloriasActuales(usuarioId, perfil),
                nutricion.gastoEstimado(perfil),
                null,
                perfil.alturaCm() == null ? null : perfil.alturaCm() / 100.0,
                perfil.diasPorSemana(),
                perfil.minutosPorSesion());

        Map<AccionAjuste, PoliticaAjuste.Puntuacion> usuario = new EnumMap<>(AccionAjuste.class);
        Map<AccionAjuste, PoliticaAjuste.Puntuacion> global = new EnumMap<>(AccionAjuste.class);
        for (AccionAjuste accion : AccionAjuste.values()) {
            usuario.put(accion, puntuacion(memoria.promedioDelUsuario(usuarioId, accion.name())));
            global.put(accion, puntuacion(memoria.promedioDelObjetivo(objetivo, accion.name())));
        }
        return new PercepcionPlanes(usuarioId, null, objetivo, saludRequiereValoracion, ajusteReciente, contexto,
                usuario, global);
    }

    @Override
    public DecisionPlanes decidir(PercepcionPlanes p) {
        if (p.informe() == null) {
            return DecisionPlanes.mantener(p.usuarioId(), p.objetivo(), null, "Sin informe de progreso.");
        }
        String estado = p.informe().estado();
        if ("EN_RITMO".equals(estado) || "BAJA_ADHERENCIA".equals(estado)) {
            return DecisionPlanes.mantener(p.usuarioId(), p.objetivo(), estado, "Sin cambios que proponer.");
        }
        List<AccionAjuste> candidatas = ReglasAjuste.permitidas(p.objetivo(), estado, p.informe().direccion());
        if (p.restriccionSalud()) {
            if (candidatas.isEmpty() || candidatas.get(0) == AccionAjuste.MANTENER) {
                return DecisionPlanes.mantener(p.usuarioId(), p.objetivo(), estado, RAZON_SALUD);
            }
            return new DecisionPlanes(p.usuarioId(), p.objetivo(), estado, candidatas.get(0), true, RAZON_SALUD,
                    Map.of());
        }
        if (p.ajusteReciente()) {
            return DecisionPlanes.mantener(p.usuarioId(), p.objetivo(), estado, RAZON_RECIENTE);
        }
        // Reglas de seguridad obligatorias: una accion que las viola se descarta.
        List<AccionAjuste> seguras = candidatas.stream()
                .filter(a -> ReglasAjuste.violacion(a, p.contexto()) == null)
                .toList();
        AccionAjuste elegida = politica.elegir(seguras, p.puntuacionesUsuario(), p.puntuacionesGlobales());
        if (elegida == AccionAjuste.MANTENER) {
            return DecisionPlanes.mantener(p.usuarioId(), p.objetivo(), estado,
                    candidatas.isEmpty() ? "Sin cambios que proponer." : SIN_AJUSTE_SEGURO);
        }
        return new DecisionPlanes(p.usuarioId(), p.objetivo(), estado, elegida, false,
                ReglasAjuste.razonDe(p.objetivo(), estado, elegida), parametros(elegida, p.contexto()));
    }

    @Override
    public void actuar(DecisionPlanes d) {
        if (!d.propone()) {
            metricas.decision(NOMBRE, String.valueOf(d.estado()), AccionAjuste.MANTENER.name());
            return;
        }
        EstadoAjuste estadoInicial = d.bloqueada() ? EstadoAjuste.BLOQUEADA_POR_SALUD : EstadoAjuste.PROPUESTO;
        String parametros = aJson(d.parametros());
        AjustePlan ajuste = tx.execute(estado -> {
            AjustePlan guardado = ajustes.save(new AjustePlan(d.usuarioId(), d.accion().name(), d.razon(), parametros,
                    estadoInicial));
            memoria.save(new AgenteMemoria(d.usuarioId(), NOMBRE, d.objetivo(), d.estado(), d.accion().name(),
                    String.valueOf(guardado.getId()), null));
            return guardado;
        });
        metricas.decision(NOMBRE, d.estado(), d.accion().name());
        log.info("[AGENTE PLANES] usuario={} estado={} accion={} bloqueada={} razon={}",
                d.usuarioId(), d.estado(), d.accion(), d.bloqueada(), d.razon());
        metricas.ajuste(estadoInicial.name());
        if (d.bloqueada()) {
            avisos.avisar(d.usuarioId(), "AJUSTE_BLOQUEADO", "Consulta a tu profesional de salud", d.razon());
        } else {
            avisos.avisar(d.usuarioId(), "AJUSTE_SUGERIDO", "Tienes un ajuste sugerido", d.razon());
        }
    }

    /** Recompensa de un ajuste (0 si el usuario lo rechazo). Actualiza el promedio de su accion. */
    @Override
    public void aprender(Long usuarioId, double recompensa, String contexto) {
        tx.executeWithoutResult(estado -> memoria.findFirstByAgenteAndReferencia(NOMBRE, contexto).ifPresent(m -> {
            m.registrarRecompensa(recompensa, LocalDateTime.now());
            Double promedio = memoria.promedioGlobal(m.getAccion());
            metricas.recompensaPromedio(m.getAccion(), promedio == null ? 0.0 : promedio);
        }));
    }

    ReglasAjuste.Contexto contextoDe(Long usuarioId, PerfilRemoto perfil) {
        return new ReglasAjuste.Contexto(perfil.sexo() == Sexo.MASCULINO, nutricion.caloriasActuales(usuarioId, perfil),
                nutricion.gastoEstimado(perfil), null,
                perfil.alturaCm() == null ? null : perfil.alturaCm() / 100.0,
                perfil.diasPorSemana(), perfil.minutosPorSesion());
    }

    private static PoliticaAjuste.Puntuacion puntuacion(List<Object[]> filas) {
        Object[] fila = filas.get(0);
        if (fila[0] == null) {
            return new PoliticaAjuste.Puntuacion(0.0, 0);
        }
        return new PoliticaAjuste.Puntuacion(((Number) fila[0]).doubleValue(), ((Number) fila[1]).longValue());
    }

    private static Map<String, Object> parametros(AccionAjuste accion, ReglasAjuste.Contexto c) {
        Map<String, Object> parametros = new LinkedHashMap<>();
        int delta = ReglasAjuste.deltaCalorias(accion);
        parametros.put("caloriasActuales", c.caloriasActuales());
        if (delta != 0) {
            parametros.put("caloriasNuevas", c.caloriasActuales() + delta);
        }
        if (accion == AccionAjuste.AUMENTAR_VOLUMEN) {
            parametros.put("volumenPct", Math.round(ReglasAjuste.FACTOR_VOLUMEN * 100));
        }
        if (accion == AccionAjuste.SEMANA_DESCARGA) {
            parametros.put("volumenPct", -Math.round(ReglasAjuste.FACTOR_DESCARGA * 100));
            parametros.put("dias", ReglasAjuste.DIAS_DESCARGA);
        }
        return parametros;
    }

    private String aJson(Object valor) {
        try {
            return json.writeValueAsString(valor);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo guardar el ajuste", e);
        }
    }
}
