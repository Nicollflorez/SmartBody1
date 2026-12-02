package com.smartbody.planes.controller;

import com.smartbody.comun.seguridad.UsuarioAutenticado;
import com.smartbody.planes.agente.AgentePlanesServicio;
import com.smartbody.planes.agente.AjusteResponse;
import com.smartbody.planes.cliente.PerfilCliente;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Ajustes propuestos por el agente de planes: el usuario los ve, los acepta o los rechaza. */
@RestController
@RequestMapping("/api/ajustes")
public class AjustesController {

    private final AgentePlanesServicio servicio;
    private final PerfilCliente perfilCliente;

    public AjustesController(AgentePlanesServicio servicio, PerfilCliente perfilCliente) {
        this.servicio = servicio;
        this.perfilCliente = perfilCliente;
    }

    @GetMapping("/pendientes")
    public List<AjusteResponse> pendientes(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        return servicio.pendientes(usuario.id());
    }

    @PostMapping("/{id}/aceptar")
    public AjusteResponse aceptar(@AuthenticationPrincipal UsuarioAutenticado usuario, @PathVariable Long id) {
        return servicio.aceptar(usuario.id(), id, perfilCliente.delUsuarioActual());
    }

    @PostMapping("/{id}/rechazar")
    public AjusteResponse rechazar(@AuthenticationPrincipal UsuarioAutenticado usuario, @PathVariable Long id) {
        return servicio.rechazar(usuario.id(), id);
    }
}
