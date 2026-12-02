package com.smartbody.progreso.agente;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Formulas y umbrales del agente de progreso. Son funciones puras: se prueban sin base de datos.
 *
 * El avance se mide en kg a favor del objetivo: en perder peso baja el peso, en ganar masa sube.
 * Asi el mismo calculo sirve para los dos sentidos ("en ganar masa los signos se invierten").
 */
public final class ReglasAgente {

    public static final String PERDER_PESO = "PERDER_PESO";
    public static final String GANAR_MASA = "GANAR_MASA";
    public static final String MANTENER_PESO = "MANTENER_PESO";

    public static final double LIMITE_DEMASIADO_RAPIDO = 1.5;
    public static final double LIMITE_ADELANTADO = 1.15;
    public static final double LIMITE_ESTANCADO = 0.85;
    public static final double ADHERENCIA_MINIMA = 0.60;
    public static final double TOLERANCIA_MANTENER_KG = 1.0;
    public static final double PESO_HISTORIAL_FACTOR = 0.7;
    public static final double FACTOR_MINIMO = 0.5;
    public static final double FACTOR_MAXIMO = 2.0;
    public static final int DIAS_MINIMOS_PERCEPCION = 7;
    public static final int DIAS_VENTANA_ADHERENCIA = 14;
    public static final int DIAS_HASTA_RECOMPENSA = 14;

    private ReglasAgente() {
    }

    public static boolean esPerder(String objetivo) {
        return PERDER_PESO.equals(objetivo);
    }

    public static boolean esMantener(String objetivo) {
        return MANTENER_PESO.equals(objetivo);
    }

    /** Semanas (con decimales) entre dos instantes; precision de milisegundos para no perder tiempo corto. */
    public static double semanas(LocalDateTime desde, LocalDateTime hasta) {
        return Duration.between(desde, hasta).toMillis() / (7.0 * 24 * 60 * 60 * 1000);
    }

    /** Avance en kg a favor del objetivo: positivo cuando el usuario va en la direccion esperada. */
    public static double avanceKg(String objetivo, double pesoInicial, double pesoActual) {
        return esPerder(objetivo) ? pesoInicial - pesoActual : pesoActual - pesoInicial;
    }

    public static double ritmoReal(String objetivo, double pesoInicial, double pesoActual, double semanasTranscurridas) {
        return avanceKg(objetivo, pesoInicial, pesoActual) / semanasTranscurridas;
    }

    public static double ritmoEsperado(double pesoInicial, double pesoObjetivo, double semanasEstimadas) {
        return Math.abs(pesoInicial - pesoObjetivo) / semanasEstimadas;
    }

    public static double ratio(double ritmoReal, double ritmoEsperado) {
        return ritmoReal / ritmoEsperado;
    }

    /**
     * Estado del usuario frente a su estimacion. En mantener peso no hay ritmo: se usa la desviacion
     * en kg respecto al peso de referencia.
     */
    public static EstadoAgente clasificar(String objetivo, double ratio, double adherencia, double desviacionKg) {
        if (esMantener(objetivo)) {
            return Math.abs(desviacionKg) <= TOLERANCIA_MANTENER_KG ? EstadoAgente.EN_RITMO : EstadoAgente.ESTANCADO;
        }
        if (adherencia < ADHERENCIA_MINIMA && ratio < LIMITE_ESTANCADO) {
            return EstadoAgente.BAJA_ADHERENCIA;
        }
        if (ratio > LIMITE_DEMASIADO_RAPIDO) {
            // En ganar masa un ritmo muy alto se trata como adelantado: el plan de ganancia admite semana de descarga.
            return esPerder(objetivo) ? EstadoAgente.DEMASIADO_RAPIDO : EstadoAgente.ADELANTADO;
        }
        if (ratio > LIMITE_ADELANTADO) {
            return EstadoAgente.ADELANTADO;
        }
        if (ratio >= LIMITE_ESTANCADO) {
            return EstadoAgente.EN_RITMO;
        }
        return EstadoAgente.ESTANCADO;
    }

    /** SUBE o BAJA cuando el usuario se aleja del peso de referencia; null si esta dentro de la tolerancia. */
    public static String direccionMantener(double desviacionKg) {
        if (Math.abs(desviacionKg) <= TOLERANCIA_MANTENER_KG) {
            return null;
        }
        return desviacionKg > 0 ? "SUBE" : "BAJA";
    }

    /** Media movil exponencial: factor = 0,7 * factor + 0,3 * observado, recortado a [0,5 ; 2,0]. */
    public static double actualizarFactor(double factorAnterior, double observado) {
        return recortarFactor(PESO_HISTORIAL_FACTOR * factorAnterior + (1 - PESO_HISTORIAL_FACTOR) * observado);
    }

    public static double recortarFactor(double factor) {
        return Math.max(FACTOR_MINIMO, Math.min(FACTOR_MAXIMO, factor));
    }

    /** Estimacion de Weka corregida: un factor bajo (va mas lento) alarga las semanas. */
    public static double semanasAjustadas(double semanasWeka, double factor) {
        return semanasWeka / factor;
    }

    /** Recompensa de un ajuste: 1 si el ritmo real coincide con la meta, 0 si se aleja el doble o mas. */
    public static double recompensaAjuste(double ritmoReal, double ritmoMeta) {
        return Math.max(0, 1 - Math.abs(ritmoReal - ritmoMeta) / Math.abs(ritmoMeta));
    }

    public static double recompensaMantener(double desviacionKg) {
        return Math.max(0, 1 - Math.abs(desviacionKg) / 2);
    }

    /** Recompensa a los 14 dias de aplicar un ajuste, segun el objetivo. */
    public static double recompensa(String objetivo, double pesoEnAjuste, double pesoActual, double semanas,
                                    double ritmoMeta, double pesoReferencia) {
        if (esMantener(objetivo)) {
            return recompensaMantener(pesoActual - pesoReferencia);
        }
        return recompensaAjuste(ritmoReal(objetivo, pesoEnAjuste, pesoActual, semanas), ritmoMeta);
    }

    public static double redondear1(double valor) {
        return Math.round(valor * 10) / 10.0;
    }

    public static double redondear3(double valor) {
        return Math.round(valor * 1000) / 1000.0;
    }
}
