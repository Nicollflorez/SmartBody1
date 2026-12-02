package com.smartbody.comun.nutricion;

/**
 * Limites de seguridad nutricional compartidos por progreso (estimacion de semanas) y planes
 * (planes y ajustes automaticos). Son los mismos valores que ya usaba progreso: centralizarlos
 * no cambia el comportamiento de la estimacion.
 */
public final class ReglasSeguridadNutricion {

    public static final int CALORIAS_MINIMAS_HOMBRE = 1500;
    public static final int CALORIAS_MINIMAS_MUJER = 1200;
    public static final double IMC_MINIMO_OBJETIVO = 18.5;
    public static final double BALANCE_MAXIMO_KCAL = 600.0;

    private ReglasSeguridadNutricion() {
    }

    public static int caloriasMinimas(boolean masculino) {
        return masculino ? CALORIAS_MINIMAS_HOMBRE : CALORIAS_MINIMAS_MUJER;
    }

    /** Verdadero si el peso objetivo deja un IMC de 18,5 o mas. */
    public static boolean imcObjetivoSeguro(double pesoObjetivoKg, double alturaM) {
        return pesoObjetivoKg / (alturaM * alturaM) >= IMC_MINIMO_OBJETIVO;
    }

    /** Verdadero si la diferencia diaria con el gasto no supera el maximo permitido. */
    public static boolean balanceSeguro(int balanceKcal) {
        return balanceKcal <= BALANCE_MAXIMO_KCAL;
    }
}
