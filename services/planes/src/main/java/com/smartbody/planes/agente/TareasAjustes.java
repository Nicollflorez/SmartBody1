package com.smartbody.planes.agente;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Tareas horarias de los ajustes: caducar las propuestas sin respuesta y revertir las semanas de descarga. */
@Component
public class TareasAjustes {

    private final AgentePlanesServicio servicio;

    public TareasAjustes(AgentePlanesServicio servicio) {
        this.servicio = servicio;
    }

    @Scheduled(cron = "${smartbody.agentes.cron-mantenimiento:0 0 * * * *}")
    public void mantenimiento() {
        servicio.expirarCaducados();
        servicio.revertirDescargas();
    }
}
