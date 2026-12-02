package com.smartbody.progreso.agente;

/**
 * Adherencia medida por planes (sesiones completadas frente a las planificadas en la ventana).
 * {@code registradaAlguna} indica si el usuario ha marcado alguna sesion; si no, se usa lo declarado.
 */
public record AdherenciaRemota(long sesionesCompletadas, long sesionesPlanificadas, boolean registradaAlguna) {
}
