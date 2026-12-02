package com.smartbody.progreso.agente;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartbody.progreso.cliente.ClienteUsuarioYPlanes;
import com.smartbody.progreso.entity.AgenteMemoria;
import com.smartbody.progreso.entity.FactorRespuesta;
import com.smartbody.progreso.entity.Medida;
import com.smartbody.progreso.entity.Prediccion;
import com.smartbody.progreso.repository.AgenteMemoriaRepository;
import com.smartbody.progreso.repository.FactorRespuestaRepository;
import com.smartbody.progreso.repository.MedidaRepository;
import com.smartbody.progreso.repository.PrediccionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Orquesta al agente de progreso: lo dispara tras una medida, en la tarea semanal y al cumplirse
 * las 2 semanas de cada ajuste, y procesa el ajuste que planes confirma.
 * Con SMARTBODY_AGENTES_ENABLED=false no hace nada.
 */
@Service
public class AgenteProgresoServicio {

    private static final Logger log = LoggerFactory.getLogger(AgenteProgresoServicio.class);
    private static final int DIAS_SIN_MEDIDA_PARA_SEGUIMIENTO = 7;

    private final AgenteProgreso agente;
    private final MedidaRepository medidas;
    private final PrediccionRepository predicciones;
    private final AgenteMemoriaRepository memoria;
    private final FactorRespuestaRepository factores;
    private final ClienteAgentesPlanes planes;
    private final RegistroMensajesAgente registro;
    private final AgenteMetricas metricas;
    private final ObjectMapper json;
    private final TransactionTemplate tx;
    private final boolean habilitado;
    private final ClienteUsuarioYPlanes clienteUsuario;
    private final int diasRecompensa;

    public AgenteProgresoServicio(AgenteProgreso agente, MedidaRepository medidas, PrediccionRepository predicciones,
                                  AgenteMemoriaRepository memoria, FactorRespuestaRepository factores,
                                  ClienteAgentesPlanes planes, RegistroMensajesAgente registro, AgenteMetricas metricas,
                                  ObjectMapper json, PlatformTransactionManager transacciones,
                                  @Value("${smartbody.agentes.enabled:true}") boolean habilitado,
                                  ClienteUsuarioYPlanes clienteUsuario,
                                  @Value("${smartbody.agentes.dias-recompensa:14}") int diasRecompensa) {
        this.clienteUsuario = clienteUsuario;
        this.diasRecompensa = diasRecompensa;
        this.agente = agente;
        this.medidas = medidas;
        this.predicciones = predicciones;
        this.memoria = memoria;
        this.factores = factores;
        this.planes = planes;
        this.registro = registro;
        this.metricas = metricas;
        this.json = json;
        this.tx = new TransactionTemplate(transacciones);
        this.habilitado = habilitado;
    }

    /** Un ciclo completo para un usuario. Los errores se registran: nunca llegan al usuario. */
    public void ejecutarPara(Long usuarioId) {
        if (!habilitado) {
            return;
        }
        try {
            PercepcionProgreso percepcion = agente.percibir(usuarioId);
            if (percepcion != null) {
                agente.actuar(agente.decidir(percepcion));
            }
        } catch (RuntimeException e) {
            log.warn("El agente de progreso no pudo evaluar al usuario {}: {}", usuarioId, e.getMessage());
        }
    }

    /** Tarea semanal: usuarios con estimacion y sin medidas en los ultimos 7 dias. */
    public void seguimientoSemanal() {
        if (!habilitado) {
            return;
        }
        LocalDateTime limite = LocalDateTime.now().minusDays(DIAS_SIN_MEDIDA_PARA_SEGUIMIENTO);
        for (Long usuarioId : predicciones.usuariosConPrediccion()) {
            boolean sinMedidaReciente = medidas.findFirstByUsuarioIdOrderByRegistradoEnDesc(usuarioId)
                    .map(m -> m.getRegistradoEn().isBefore(limite))
                    .orElse(true);
            if (sinMedidaReciente) {
                ejecutarPara(usuarioId);
            }
        }
    }

    /** Envia a planes la recompensa de los ajustes que ya cumplieron 14 dias. */
    public void procesarRecompensasPendientes() {
        if (!habilitado) {
            return;
        }
        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime limite = ahora.minusDays(diasRecompensa);
        List<AgenteMemoria> pendientes = memoria.findByAgenteAndAccionAndRecompensaIsNullAndCreadoEnBefore(
                AgenteProgreso.NOMBRE, AgenteProgreso.ACCION_AJUSTE, limite);
        for (AgenteMemoria ajuste : pendientes) {
            try {
                enviarRecompensa(ajuste, ahora);
            } catch (RuntimeException e) {
                log.warn("No se pudo calcular la recompensa del ajuste {}: {}", ajuste.getReferencia(), e.getMessage());
            }
        }
    }

    private void enviarRecompensa(AgenteMemoria ajuste, LocalDateTime ahora) {
        AjusteMemoria datos = leerAjuste(ajuste.getParametros());
        double pesoActual = medidas.findFirstByUsuarioIdOrderByRegistradoEnDesc(ajuste.getUsuarioId())
                .map(Medida::getPesoKg)
                .orElse(datos.pesoEnAjuste());
        double semanas = ReglasAgente.semanas(ajuste.getCreadoEn(), ahora);
        double recompensa = ReglasAgente.recompensa(datos.objetivo(), datos.pesoEnAjuste(), pesoActual, semanas,
                datos.ritmoMeta(), datos.pesoReferencia());
        String mensajeId = UUID.randomUUID().toString();
        RecompensaAgente mensaje = new RecompensaAgente(mensajeId, ajuste.getUsuarioId(),
                Long.valueOf(ajuste.getReferencia()), ReglasAgente.redondear3(recompensa));
        try {
            planes.enviarRecompensa(mensaje);
            registro.registrarEnviado(mensajeId, AgenteProgreso.NOMBRE, "PLANES", "RECOMPENSA", mensaje);
            metricas.mensaje("RECOMPENSA", "ENVIADO");
        } catch (RuntimeException e) {
            // Sin confirmacion no se marca la recompensa: se reintenta en la siguiente ejecucion.
            registro.registrarFallido(mensajeId, AgenteProgreso.NOMBRE, "PLANES", "RECOMPENSA", mensaje);
            metricas.mensaje("RECOMPENSA", "FALLIDO");
            return;
        }
        agente.aprender(ajuste.getUsuarioId(), recompensa, ajuste.getReferencia());
    }

    /**
     * Planes confirma que el usuario acepto un ajuste: se recalcula la estimacion corregida y se guarda
     * la memoria que permitira medir la recompensa a los 14 dias. Devuelve RECIBIDO o DUPLICADO.
     */
    public String recibirAjustePlan(AjusteAplicadoMensaje mensaje) {
        if (!habilitado) {
            return "DESHABILITADO";
        }
        if (registro.yaRecibido(mensaje.mensajeId())) {
            return "DUPLICADO";
        }
        registro.registrarRecibido(mensaje.mensajeId(), "PLANES", AgenteProgreso.NOMBRE, "AJUSTE_APLICADO", mensaje);
        tx.executeWithoutResult(estado -> {
            // Un mismo ajuste se registra una sola vez aunque llegue con otro mensajeId.
            boolean yaRegistrado = memoria.findFirstByUsuarioIdAndAgenteAndAccionAndReferencia(mensaje.usuarioId(),
                    AgenteProgreso.NOMBRE, AgenteProgreso.ACCION_AJUSTE, String.valueOf(mensaje.ajusteId())).isPresent();
            if (yaRegistrado) {
                return;
            }
            Optional<Prediccion> ultima = predicciones
                    .findByUsuarioIdOrderByFechaPrediccionDesc(mensaje.usuarioId()).stream().findFirst();
            if (ultima.isPresent()) {
                registrarAjusteConEstimacion(mensaje, ultima.get());
            } else {
                registrarAjusteMantenerPeso(mensaje);
            }
        });
        metricas.mensaje("AJUSTE_APLICADO", "RECIBIDO");
        return "RECIBIDO";
    }

    /** Ajuste de una estimacion de Weka: se corrige la estimacion y se guarda la memoria para la recompensa. */
    private void registrarAjusteConEstimacion(AjusteAplicadoMensaje mensaje, Prediccion p) {
        double factor = factores.findById(mensaje.usuarioId()).map(FactorRespuesta::getFactor).orElse(1.0);
        double semanasAjustadas = ReglasAgente.semanasAjustadas(p.getSemanasEstimadas(), factor);
        p.setSemanasAjustadas(ReglasAgente.redondear1(semanasAjustadas));
        p.setFechaAjustada(p.getFechaPrediccion().toLocalDate().plusDays(Math.round(semanasAjustadas * 7)));
        p.setFactorAplicado(ReglasAgente.redondear3(factor));
        double pesoEnAjuste = pesoActual(mensaje.usuarioId(), p.getPesoInicialKg());
        double ritmoMeta = ReglasAgente.ritmoEsperado(p.getPesoInicialKg(), p.getPesoObjetivoKg(), p.getSemanasEstimadas());
        guardarAjuste(mensaje, p.getObjetivo(),
                new AjusteMemoria(p.getObjetivo(), pesoEnAjuste, p.getPesoInicialKg(), ritmoMeta));
    }

    /** Ajuste de mantener peso (sin estimacion): la referencia es la primera medida del usuario. */
    private void registrarAjusteMantenerPeso(AjusteAplicadoMensaje mensaje) {
        if (clienteUsuario.objetivoDeUsuario(mensaje.usuarioId()).filter(ReglasAgente::esMantener).isEmpty()) {
            return;
        }
        List<Medida> historial = medidas.findByUsuarioIdOrderByRegistradoEnAsc(mensaje.usuarioId());
        if (historial.isEmpty()) {
            return;
        }
        double referencia = historial.get(0).getPesoKg();
        double pesoEnAjuste = pesoActual(mensaje.usuarioId(), referencia);
        guardarAjuste(mensaje, ReglasAgente.MANTENER_PESO,
                new AjusteMemoria(ReglasAgente.MANTENER_PESO, pesoEnAjuste, referencia, 0));
    }

    private double pesoActual(Long usuarioId, double respaldo) {
        return medidas.findFirstByUsuarioIdOrderByRegistradoEnDesc(usuarioId).map(Medida::getPesoKg).orElse(respaldo);
    }

    private void guardarAjuste(AjusteAplicadoMensaje mensaje, String objetivo, AjusteMemoria datos) {
        memoria.save(new AgenteMemoria(mensaje.usuarioId(), AgenteProgreso.NOMBRE, objetivo, null,
                AgenteProgreso.ACCION_AJUSTE, String.valueOf(mensaje.ajusteId()), aJson(datos)));
    }

    /** Ultimo estado percibido y recordatorio vigente (menos de 7 dias), para la pantalla de seguimiento. */
    public Optional<String> estadoPercibido(Long usuarioId) {
        return memoria.findFirstByUsuarioIdAndAgenteAndAccionOrderByCreadoEnDesc(usuarioId, AgenteProgreso.NOMBRE,
                AgenteProgreso.ACCION_PERCEPCION).map(AgenteMemoria::getEstadoPercibido);
    }

    public Optional<String> recordatorioVigente(Long usuarioId) {
        return memoria.findFirstByUsuarioIdAndAgenteAndAccionOrderByCreadoEnDesc(usuarioId, AgenteProgreso.NOMBRE,
                AgenteProgreso.ACCION_RECORDATORIO)
                .filter(m -> m.getCreadoEn().isAfter(LocalDateTime.now().minusDays(DIAS_SIN_MEDIDA_PARA_SEGUIMIENTO)))
                .map(m -> extraerMensaje(m.getParametros()));
    }

    private AjusteMemoria leerAjuste(String parametros) {
        try {
            return json.readValue(parametros, AjusteMemoria.class);
        } catch (Exception e) {
            throw new IllegalStateException("Memoria de ajuste ilegible", e);
        }
    }

    private String extraerMensaje(String parametros) {
        try {
            return json.readTree(parametros).path("mensaje").asText(null);
        } catch (Exception e) {
            return null;
        }
    }

    private String aJson(Object valor) {
        try {
            return json.writeValueAsString(valor);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo guardar la memoria del agente", e);
        }
    }
}
