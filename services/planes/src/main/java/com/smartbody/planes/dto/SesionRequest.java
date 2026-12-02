package com.smartbody.planes.dto;

import jakarta.validation.constraints.NotNull;

/** Marca una sesion de la rutina como completada (hoy). */
public record SesionRequest(@NotNull(message = "La rutina es obligatoria") Long rutinaId,
                            @NotNull(message = "El día de la rutina es obligatorio") Integer diaRutina) {
}
