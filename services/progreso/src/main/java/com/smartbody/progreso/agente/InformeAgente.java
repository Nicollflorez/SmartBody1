package com.smartbody.progreso.agente;

import java.time.LocalDateTime;

/** Mensaje de progreso a planes: POST /internal/agentes/planes/informe. */
public record InformeAgente(String mensajeId,
                            Long usuarioId,
                            String objetivo,
                            String estado,
                            double ritmoReal,
                            double ritmoEsperado,
                            double adherencia,
                            String fuenteAdherencia,
                            LocalDateTime fecha,
                            Double pesoObjetivo,
                            String direccion) {
}
