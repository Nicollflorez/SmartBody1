package com.smartbody.progreso.agente;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/** Metricas de los agentes para Prometheus (paneles "Agentes adaptativos" en Grafana). */
@Component
public class AgenteMetricas {

    private final MeterRegistry registro;

    public AgenteMetricas(MeterRegistry registro) {
        this.registro = registro;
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
}
