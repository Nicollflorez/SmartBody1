package com.smartbody.planes.agente;

import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Seleccion de ajustes con aprendizaje epsilon-greedy. Con probabilidad epsilon explora una accion al azar;
 * si no, elige la de mayor recompensa promedio. Con pocos datos del usuario (arranque en frio) usa el
 * promedio global de los usuarios con el mismo objetivo. El Random se inyecta con semilla para las pruebas.
 */
public final class PoliticaAjuste {

    public static final int MINIMO_OBSERVACIONES_USUARIO = 2;

    /** Recompensa promedio de una accion y cuantas recompensas la respaldan. */
    public record Puntuacion(double promedio, long observaciones) {
    }

    private final Random azar;
    private final double epsilon;

    public PoliticaAjuste(Random azar, double epsilon) {
        this.azar = azar;
        this.epsilon = epsilon;
    }

    public AccionAjuste elegir(List<AccionAjuste> candidatas, Map<AccionAjuste, Puntuacion> usuario,
                               Map<AccionAjuste, Puntuacion> global) {
        if (candidatas.isEmpty()) {
            return AccionAjuste.MANTENER;
        }
        if (azar.nextDouble() < epsilon) {
            return candidatas.get(azar.nextInt(candidatas.size()));
        }
        AccionAjuste mejor = null;
        double mejorPuntuacion = Double.NEGATIVE_INFINITY;
        for (AccionAjuste accion : candidatas) {
            Double puntuacion = puntuacion(accion, usuario, global);
            if (puntuacion != null && puntuacion > mejorPuntuacion) {
                mejor = accion;
                mejorPuntuacion = puntuacion;
            }
        }
        // Sin ningun dato, la regla por defecto (la primera accion permitida).
        return mejor != null ? mejor : candidatas.get(0);
    }

    private static Double puntuacion(AccionAjuste accion, Map<AccionAjuste, Puntuacion> usuario,
                                     Map<AccionAjuste, Puntuacion> global) {
        Puntuacion propia = usuario.get(accion);
        if (propia != null && propia.observaciones() >= MINIMO_OBSERVACIONES_USUARIO) {
            return propia.promedio();
        }
        Puntuacion comun = global.get(accion);
        if (comun != null && comun.observaciones() > 0) {
            return comun.promedio();
        }
        return null;
    }
}
