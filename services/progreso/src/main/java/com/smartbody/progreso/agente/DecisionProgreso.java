package com.smartbody.progreso.agente;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Resultado del razonamiento del agente de progreso: estado, factor nuevo y lo que debe hacer. */
public record DecisionProgreso(Long usuarioId,
                               Long prediccionId,
                               String objetivo,
                               EstadoAgente estado,
                               double pesoInicial,
                               double pesoObjetivo,
                               double pesoActual,
                               double ritmoReal,
                               double ritmoEsperado,
                               double ratio,
                               double adherencia,
                               String fuenteAdherencia,
                               String direccion,
                               double factorNuevo,
                               double semanasEstimadas,
                               double semanasAjustadas,
                               LocalDateTime fechaPrediccion,
                               String mensajeUsuario) {

    /** Solo los estados que requieren cambiar el plan se informan a planes. */
    public boolean informar() {
        return estado != EstadoAgente.EN_RITMO && estado != EstadoAgente.BAJA_ADHERENCIA;
    }

    public LocalDate fechaAjustada() {
        return fechaPrediccion.toLocalDate().plusDays(Math.round(semanasAjustadas * 7));
    }
}
