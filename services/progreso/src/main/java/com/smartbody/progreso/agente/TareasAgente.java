package com.smartbody.progreso.agente;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Tareas programadas del agente de progreso. El horario semanal se configura con SMARTBODY_AGENTES_CRON. */
@Component
public class TareasAgente {

    private final AgenteProgresoServicio servicio;

    public TareasAgente(AgenteProgresoServicio servicio) {
        this.servicio = servicio;
    }

    @Scheduled(cron = "${smartbody.agentes.cron-seguimiento:0 0 6 * * MON}")
    public void seguimientoSemanal() {
        servicio.seguimientoSemanal();
    }

    @Scheduled(cron = "${smartbody.agentes.cron-recompensas:0 0 * * * *}")
    public void recompensasPendientes() {
        servicio.procesarRecompensasPendientes();
    }
}
