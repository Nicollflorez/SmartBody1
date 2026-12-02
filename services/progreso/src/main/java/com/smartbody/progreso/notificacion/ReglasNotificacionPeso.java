package com.smartbody.progreso.notificacion;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Decide que avisos corresponden a una medida nueva. Funcion pura: se prueba sin base de datos.
 *
 * Cambios menores de 0,1 kg no generan aviso (evita ruido). Mantener peso no tiene aviso de peso:
 * su seguimiento lo hace el agente de progreso con un ajuste.
 */
public final class ReglasNotificacionPeso {

    public static final String TIPO_PESO_BAJO = "PESO_BAJO";
    public static final String TIPO_PESO_SUBIO = "PESO_SUBIO";
    public static final String TIPO_OBJETIVO = "OBJETIVO_ALCANZADO";

    static final double CAMBIO_MINIMO_KG = 0.1;

    /** Aviso listo para guardar. */
    public record Aviso(String tipo, String titulo, String mensaje) {
    }

    private ReglasNotificacionPeso() {
    }

    /**
     * @param objetivo          PERDER_PESO, GANAR_MASA, MANTENER_PESO o null si no se conoce
     * @param pesoAnterior      peso de la medida previa, o null si es la primera
     * @param pesoNuevo         peso de la medida que se acaba de registrar
     * @param pesoObjetivo      peso objetivo de la estimacion vigente, o null
     * @param objetivoYaAvisado true si ya se aviso que se alcanzo el objetivo en esta estimacion
     */
    public static List<Aviso> avisosDePeso(String objetivo, Double pesoAnterior, double pesoNuevo,
                                           Double pesoObjetivo, boolean objetivoYaAvisado) {
        List<Aviso> avisos = new ArrayList<>();
        if (objetivo == null || "MANTENER_PESO".equals(objetivo) || pesoAnterior == null) {
            return avisos;
        }
        boolean perder = "PERDER_PESO".equals(objetivo);
        double cambio = pesoNuevo - pesoAnterior;

        if (pesoObjetivo != null && !objetivoYaAvisado) {
            boolean alcanzado = perder ? pesoNuevo <= pesoObjetivo : pesoNuevo >= pesoObjetivo;
            if (alcanzado) {
                avisos.add(new Aviso(TIPO_OBJETIVO, "¡Objetivo alcanzado!",
                        "Llegaste a tu peso objetivo de " + kg(pesoObjetivo) + " kg. ¡Felicidades por tu esfuerzo!"));
            }
        }

        boolean avanza = perder ? cambio <= -CAMBIO_MINIMO_KG : cambio >= CAMBIO_MINIMO_KG;
        boolean retrocede = perder ? cambio >= CAMBIO_MINIMO_KG : cambio <= -CAMBIO_MINIMO_KG;
        if (avanza) {
            String faltan = pesoObjetivo == null || (perder ? pesoNuevo <= pesoObjetivo : pesoNuevo >= pesoObjetivo)
                    ? "" : " Te faltan " + kg(Math.abs(pesoObjetivo - pesoNuevo)) + " kg para tu objetivo.";
            avisos.add(new Aviso(perder ? TIPO_PESO_BAJO : TIPO_PESO_SUBIO,
                    perder ? "¡Has bajado de peso!" : "¡Has subido de peso!",
                    (perder ? "Bajaste " : "Subiste ") + kg(Math.abs(cambio))
                            + " kg desde tu última medida. Estás más cerca de tu objetivo." + faltan));
        } else if (retrocede) {
            avisos.add(new Aviso(perder ? TIPO_PESO_SUBIO : TIPO_PESO_BAJO,
                    perder ? "Tu peso subió" : "Tu peso bajó",
                    (perder ? "Subiste " : "Bajaste ") + kg(Math.abs(cambio))
                            + " kg desde tu última medida. Revisa las sugerencias de tu plan."));
        }
        return avisos;
    }

    private static String kg(double valor) {
        return String.format(Locale.US, "%.1f", valor).replace('.', ',');
    }
}
