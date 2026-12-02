package com.smartbody.planes.agente;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Metricas del agente de planes para Prometheus y el panel "Agentes adaptativos" de Grafana. */
@Component
public class AgentePlanesMetricas {

    private final MeterRegistry registro;
    private final Map<String, Double> recompensaPromedio = new ConcurrentHashMap<>();

    public AgentePlanesMetricas(MeterRegistry registro) {
        this.registro = registro;
        for (AccionAjuste accion : AccionAjuste.values()) {
            recompensaPromedio.put(accion.name(), 0.0);
            Gauge.builder("smartbody_agente_recompensa_promedio", recompensaPromedio,
                            mapa -> mapa.getOrDefault(accion.name(), 0.0))
                    .tag("accion", accion.name())
                    .register(registro);
        }
    }

    public void decision(String agente, String estado, String accion) {
        Counter.builder("smartbody_agente_decisiones_total")
                .tag("agente", agente)
                .tag("estado", estado)
                .tag("accion", accion)
                .register(registro)
                .increment();
    }

    public void mensaje(String tipo, String estado) {
        Counter.builder("smartbody_agente_mensajes_total")
                .tag("tipo", tipo)
                .tag("estado", estado)
                .register(registro)
                .increment();
    }

    public void ajuste(String estado) {
        Counter.builder("smartbody_ajustes_total")
                .tag("estado", estado)
                .register(registro)
                .increment();
    }

    public void recompensaPromedio(String accion, double promedio) {
        recompensaPromedio.put(accion, promedio);
    }
}
