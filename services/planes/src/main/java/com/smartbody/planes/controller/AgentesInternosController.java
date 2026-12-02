package com.smartbody.planes.controller;

import com.smartbody.planes.agente.AdherenciaRespuesta;
import com.smartbody.planes.agente.AgentePlanesServicio;
import com.smartbody.planes.agente.InformeRecibido;
import com.smartbody.planes.agente.RecompensaRecibida;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Rutas internas del agente de planes (protegidas con X-Internal-Token). */
@RestController
@RequestMapping("/internal/agentes/planes")
public class AgentesInternosController {

    private final AgentePlanesServicio servicio;

    public AgentesInternosController(AgentePlanesServicio servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/informe")
    public Map<String, String> informe(@RequestBody InformeRecibido informe) {
        return Map.of("estado", servicio.procesarInforme(informe));
    }

    @PostMapping("/recompensa")
    public Map<String, String> recompensa(@RequestBody RecompensaRecibida recompensa) {
        return Map.of("estado", servicio.procesarRecompensa(recompensa));
    }

    @GetMapping("/usuarios/{usuarioId}/adherencia")
    public AdherenciaRespuesta adherencia(@PathVariable Long usuarioId,
                                          @RequestParam(defaultValue = "14") int dias) {
        return servicio.adherencia(usuarioId, dias);
    }
}
