package com.smartbody.planes.agente;

import java.time.LocalDateTime;

/** Informe que el agente de progreso envia a planes: POST /internal/agentes/planes/informe. */
public record InformeRecibido(String mensajeId,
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
