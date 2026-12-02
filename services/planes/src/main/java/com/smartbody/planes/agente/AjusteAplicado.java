package com.smartbody.planes.agente;

import java.time.LocalDateTime;

/** Aviso a progreso de que el usuario acepto un ajuste: POST /internal/agentes/progreso/plan-ajustado. */
public record AjusteAplicado(String mensajeId,
                             Long usuarioId,
                             Long ajusteId,
                             String accion,
                             Integer caloriasNuevas,
                             Integer versionRutina,
                             LocalDateTime fecha) {
}
