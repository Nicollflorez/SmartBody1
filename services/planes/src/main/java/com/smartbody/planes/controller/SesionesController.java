package com.smartbody.planes.controller;

import com.smartbody.comun.seguridad.UsuarioAutenticado;
import com.smartbody.planes.dto.SesionRequest;
import com.smartbody.planes.dto.SesionResponse;
import com.smartbody.planes.service.SesionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Adherencia medida: sesiones de la rutina marcadas como completadas. */
@RestController
@RequestMapping("/api/routines/sesiones")
public class SesionesController {

    private final SesionService sesiones;

    public SesionesController(SesionService sesiones) {
        this.sesiones = sesiones;
    }

    @PostMapping
    public ResponseEntity<SesionResponse> registrar(@AuthenticationPrincipal UsuarioAutenticado usuario,
                                                    @Valid @RequestBody SesionRequest peticion) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(sesiones.registrar(usuario.id(), peticion.rutinaId(), peticion.diaRutina()));
    }

    @GetMapping
    public ResponseEntity<List<SesionResponse>> historial(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        return ResponseEntity.ok(sesiones.historial(usuario.id()));
    }
}
