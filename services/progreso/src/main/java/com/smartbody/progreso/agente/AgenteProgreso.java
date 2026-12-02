package com.smartbody.progreso.agente;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartbody.comun.agente.AgenteAdaptativo;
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
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Agente de progreso. Percibe la evolucion del peso del usuario frente a su estimacion de Weka,
 * decide su estado, corrige la estimacion con un factor personal aprendido e informa a planes
 * cuando el plan debe cambiar. Aprende de la recompensa que planes y el seguimiento le devuelven.
 *
 * Nunca modifica el modelo REPTree ni la estimacion original: la corregida se guarda aparte.
 */
@Component
public class AgenteProgreso implements AgenteAdaptativo<PercepcionProgreso, DecisionProgreso> {

    public static final String NOMBRE = "PROGRESO";
    public static final String ACCION_PERCEPCION = "PERCEPCION";
    public static final String ACCION_RECORDATORIO = "RECORDATORIO";
    public static final String ACCION_AJUSTE = "AJUSTE_APLICADO";
    static final String TIPO_INFORME = "INFORME";
    static final String MENSAJE_BAJA_ADHERENCIA = "Tu adherencia ha bajado. Intenta completar tus próximas sesiones; "
            + "con más sesiones podremos ajustar tu plan con más precisión.";

    private static final Logger log = LoggerFactory.getLogger(AgenteProgreso.class);

    private record AdherenciaEvaluada(double valor, String fuente) {
    }

    private final PrediccionRepository predicciones;
    private final MedidaRepository medidas;
    private final FactorRespuestaRepository factores;
    private final AgenteMemoriaRepository memoria;
    private final ClienteAgentesPlanes planes;
    private final RegistroMensajesAgente registro;
    private final AgenteMetricas metricas;
    private final TransactionTemplate tx;
    private final ObjectMapper json;

    private final int diasMinimosPercepcion;

    public AgenteProgreso(PrediccionRepository predicciones, MedidaRepository medidas,
                          FactorRespuestaRepository factores, AgenteMemoriaRepository memoria,
                          ClienteAgentesPlanes planes, RegistroMensajesAgente registro, AgenteMetricas metricas,
                          PlatformTransactionManager transacciones, ObjectMapper json,
                          @Value("${smartbody.agentes.dias-minimos-percepcion:7}") int diasMinimosPercepcion) {
        this.predicciones = predicciones;
        this.medidas = medidas;
        this.factores = factores;
        this.memoria = memoria;
        this.planes = planes;
        this.registro = registro;
        this.metricas = metricas;
        this.tx = new TransactionTemplate(transacciones);
        this.json = json;
        this.diasMinimosPercepcion = diasMinimosPercepcion;
    }

    /** Devuelve null cuando no hay datos suficientes: el agente no decide nada en ese caso. */
    @Override
    public PercepcionProgreso percibir(Long usuarioId) {
        Optional<Prediccion> ultima = predicciones.findByUsuarioIdOrderByFechaPrediccionDesc(usuarioId).stream()
                .findFirst();
        if (ultima.isEmpty()) {
            return null;
        }
        Prediccion p = ultima.get();
        List<Medida> historial = medidas.findByUsuarioIdOrderByRegistradoEnAsc(usuarioId);
        LocalDateTime ahora = LocalDateTime.now();
        if (historial.size() < 2) {
            return null;
        }
        if (Duration.between(p.getFechaPrediccion(), ahora).toDays() < diasMinimosPercepcion) {
            return null;
        }
        // Sin tiempo transcurrido no hay ritmo que medir (la division daria NaN).
        if (ReglasAgente.semanas(p.getFechaPrediccion(), ahora) <= 0) {
            return null;
        }
        double pesoActual = historial.get(historial.size() - 1).getPesoKg();
        double factor = factores.findById(usuarioId).map(FactorRespuesta::getFactor).orElse(1.0);
        AdherenciaEvaluada adherencia = adherencia(usuarioId, p);
        return new PercepcionProgreso(usuarioId, p.getId(), p.getObjetivo(), p.getPesoInicialKg(),
                p.getPesoObjetivoKg(), pesoActual, p.getSemanasEstimadas(),
                ReglasAgente.semanas(p.getFechaPrediccion(), ahora), p.getFechaPrediccion(), factor,
                adherencia.valor(), adherencia.fuente());
    }

    @Override
    public DecisionProgreso decidir(PercepcionProgreso p) {
        boolean mantener = ReglasAgente.esMantener(p.objetivo());
        double desviacion = p.pesoActual() - p.pesoInicial();
        double ritmoReal = mantener ? 0 : ReglasAgente.ritmoReal(p.objetivo(), p.pesoInicial(), p.pesoActual(),
                p.semanasTranscurridas());
        double ritmoEsperado = mantener ? 0 : ReglasAgente.ritmoEsperado(p.pesoInicial(), p.pesoObjetivo(),
                p.semanasEstimadas());
        double ratio = mantener ? 1 : ReglasAgente.ratio(ritmoReal, ritmoEsperado);
        EstadoAgente estado = ReglasAgente.clasificar(p.objetivo(), ratio, p.adherencia(), desviacion);
        // La observacion del factor es ritmo real / ritmo que predijo Weka (= ritmo esperado).
        double factorNuevo = mantener ? p.factorAnterior() : ReglasAgente.actualizarFactor(p.factorAnterior(), ratio);
        double semanasAjustadas = ReglasAgente.semanasAjustadas(p.semanasEstimadas(), factorNuevo);
        String mensaje = estado == EstadoAgente.BAJA_ADHERENCIA ? MENSAJE_BAJA_ADHERENCIA : null;
        return new DecisionProgreso(p.usuarioId(), p.prediccionId(), p.objetivo(), estado, p.pesoInicial(),
                p.pesoObjetivo(), p.pesoActual(), ritmoReal, ritmoEsperado, ratio, p.adherencia(),
                p.fuenteAdherencia(), mantener ? ReglasAgente.direccionMantener(desviacion) : null, factorNuevo,
                p.semanasEstimadas(), semanasAjustadas, p.fechaPrediccion(), mensaje);
    }

    @Override
    public void actuar(DecisionProgreso d) {
        tx.executeWithoutResult(estado -> {
            FactorRespuesta factor = factores.findById(d.usuarioId()).orElseGet(() -> new FactorRespuesta(d.usuarioId()));
            factor.actualizar(ReglasAgente.redondear3(d.factorNuevo()));
            factores.save(factor);
            predicciones.findById(d.prediccionId()).ifPresent(p -> {
                p.setSemanasAjustadas(ReglasAgente.redondear1(d.semanasAjustadas()));
                p.setFechaAjustada(d.fechaAjustada());
                p.setFactorAplicado(ReglasAgente.redondear3(d.factorNuevo()));
            });
            memoria.save(new AgenteMemoria(d.usuarioId(), NOMBRE, d.objetivo(), d.estado().name(), ACCION_PERCEPCION,
                    null, json(parametrosDe(d))));
            if (d.mensajeUsuario() != null) {
                memoria.save(new AgenteMemoria(d.usuarioId(), NOMBRE, d.objetivo(), d.estado().name(),
                        ACCION_RECORDATORIO, null, json(Map.of("mensaje", d.mensajeUsuario()))));
            }
        });
        String accion = d.mensajeUsuario() != null ? ACCION_RECORDATORIO : d.informar() ? TIPO_INFORME : "NINGUNA";
        metricas.decision(NOMBRE, d.estado().name(), accion);
        if (d.informar()) {
            enviarInforme(d);
        }
    }

    /** Guarda la recompensa del ajuste identificado por {@code contexto} (su id en planes). */
    @Override
    public void aprender(Long usuarioId, double recompensa, String contexto) {
        tx.executeWithoutResult(estado -> memoria
                .findFirstByUsuarioIdAndAgenteAndAccionAndReferencia(usuarioId, NOMBRE, ACCION_AJUSTE, contexto)
                .ifPresent(m -> m.registrarRecompensa(ReglasAgente.redondear3(recompensa), LocalDateTime.now())));
    }

    private void enviarInforme(DecisionProgreso d) {
        String mensajeId = UUID.randomUUID().toString();
        InformeAgente informe = new InformeAgente(mensajeId, d.usuarioId(), d.objetivo(), d.estado().name(),
                ReglasAgente.redondear3(d.ritmoReal()), ReglasAgente.redondear3(d.ritmoEsperado()),
                ReglasAgente.redondear3(d.adherencia()), d.fuenteAdherencia(), LocalDateTime.now(),
                d.pesoObjetivo(), d.direccion());
        try {
            planes.enviarInforme(informe);
            registro.registrarEnviado(mensajeId, NOMBRE, "PLANES", TIPO_INFORME, informe);
            metricas.mensaje(TIPO_INFORME, "ENVIADO");
        } catch (RuntimeException e) {
            log.warn("No se pudo enviar el informe del usuario {} a planes: {}", d.usuarioId(), e.getMessage());
            registro.registrarFallido(mensajeId, NOMBRE, "PLANES", TIPO_INFORME, informe);
            metricas.mensaje(TIPO_INFORME, "FALLIDO");
        }
    }

    /** Sin adherencia medida se usa lo que declaro el usuario; si tampoco lo declaro, no se penaliza. */
    private AdherenciaEvaluada adherencia(Long usuarioId, Prediccion p) {
        Optional<AdherenciaRemota> remota = planes.adherencia(usuarioId, ReglasAgente.DIAS_VENTANA_ADHERENCIA);
        if (remota.isPresent() && remota.get().registradaAlguna() && remota.get().sesionesPlanificadas() > 0) {
            double valor = Math.min(1.0,
                    (double) remota.get().sesionesCompletadas() / remota.get().sesionesPlanificadas());
            return new AdherenciaEvaluada(valor, "MEDIDA");
        }
        double declarada = p.getAdherenciaDeclaradaPct() == null ? 100.0 : p.getAdherenciaDeclaradaPct();
        return new AdherenciaEvaluada(declarada / 100.0, "DECLARADA");
    }

    private static Map<String, Object> parametrosDe(DecisionProgreso d) {
        Map<String, Object> parametros = new LinkedHashMap<>();
        parametros.put("ratio", ReglasAgente.redondear3(d.ratio()));
        parametros.put("ritmoReal", ReglasAgente.redondear3(d.ritmoReal()));
        parametros.put("ritmoEsperado", ReglasAgente.redondear3(d.ritmoEsperado()));
        parametros.put("adherencia", ReglasAgente.redondear3(d.adherencia()));
        parametros.put("fuenteAdherencia", d.fuenteAdherencia());
        parametros.put("factor", ReglasAgente.redondear3(d.factorNuevo()));
        parametros.put("semanasAjustadas", ReglasAgente.redondear1(d.semanasAjustadas()));
        return parametros;
    }

    String json(Object valor) {
        try {
            return json.writeValueAsString(valor);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo guardar la memoria del agente", e);
        }
    }
}
