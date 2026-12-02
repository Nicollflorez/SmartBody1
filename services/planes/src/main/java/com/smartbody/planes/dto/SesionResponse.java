package com.smartbody.planes.dto;

import com.smartbody.planes.entity.SesionCompletada;

import java.time.LocalDate;

/** Sesion completada tal como la ve el usuario. */
public record SesionResponse(Long id, Long rutinaId, int diaRutina, LocalDate fecha) {

    public static SesionResponse desde(SesionCompletada s) {
        return new SesionResponse(s.getId(), s.getRutinaId(), s.getDiaRutina(), s.getFecha());
    }
}
