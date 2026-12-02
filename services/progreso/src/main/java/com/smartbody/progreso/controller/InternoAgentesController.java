package com.smartbody.progreso.controller;

import com.smartbody.progreso.agente.AgenteProgresoServicio;
import com.smartbody.progreso.agente.AjusteAplicadoMensaje;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Rutas internas del agente de progreso (protegidas con X-Internal-Token). */
@RestController
@RequestMapping("/internal/agentes/progreso")
public class InternoAgentesController {

    private final AgenteProgresoServicio servicio;

    public InternoAgentesController(AgenteProgresoServicio servicio) {
        this.servicio = servicio;
    }

    /** Planes avisa que el usuario acepto un ajuste de su plan o rutina. */
    @PostMapping("/plan-ajustado")
    public Map<String, String> planAjustado(@RequestBody AjusteAplicadoMensaje mensaje) {
        return Map.of("estado", servicio.recibirAjustePlan(mensaje));
    }
}
