package com.smartbody.progreso.agente;

import java.time.LocalDateTime;

/** Datos que el agente de progreso reune de un usuario antes de decidir. */
public record PercepcionProgreso(Long usuarioId,
                                 Long prediccionId,
                                 String objetivo,
                                 double pesoInicial,
                                 double pesoObjetivo,
                                 double pesoActual,
                                 double semanasEstimadas,
                                 double semanasTranscurridas,
                                 LocalDateTime fechaPrediccion,
                                 double factorAnterior,
                                 double adherencia,
                                 String fuenteAdherencia) {
}
