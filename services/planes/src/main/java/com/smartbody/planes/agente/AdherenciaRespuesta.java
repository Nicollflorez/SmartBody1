package com.smartbody.planes.agente;

/** Adherencia medida que planes entrega a progreso: sesiones completadas frente a las planificadas. */
public record AdherenciaRespuesta(long sesionesCompletadas, long sesionesPlanificadas, boolean registradaAlguna) {
}
