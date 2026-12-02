package com.smartbody.progreso.agente;

import java.time.LocalDateTime;

/** Mensaje de planes a progreso cuando el usuario acepta un ajuste: POST /internal/agentes/progreso/plan-ajustado. */
public record AjusteAplicadoMensaje(String mensajeId,
                                    Long usuarioId,
                                    Long ajusteId,
                                    String accion,
                                    Integer caloriasNuevas,
                                    Integer versionRutina,
                                    LocalDateTime fecha) {
}
