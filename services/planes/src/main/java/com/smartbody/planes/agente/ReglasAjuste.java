package com.smartbody.planes.agente;

import com.smartbody.comun.nutricion.ReglasSeguridadNutricion;

import java.util.List;

import static com.smartbody.planes.agente.AccionAjuste.AGREGAR_CARDIO;
import static com.smartbody.planes.agente.AccionAjuste.AUMENTAR_CALORIAS;
import static com.smartbody.planes.agente.AccionAjuste.AUMENTAR_VOLUMEN;
import static com.smartbody.planes.agente.AccionAjuste.MANTENER;
import static com.smartbody.planes.agente.AccionAjuste.REDUCIR_CALORIAS;
import static com.smartbody.planes.agente.AccionAjuste.SEMANA_DESCARGA;

/**
 * Tabla de acciones permitidas por objetivo y estado, y reglas de seguridad obligatorias.
 * Funciones puras: se prueban sin base de datos.
 */
public final class ReglasAjuste {

    public static final int DELTA_CALORIAS = 150;
    public static final double FACTOR_VOLUMEN = 0.10;
    public static final double FACTOR_DESCARGA = 0.30;
    public static final int DIAS_DESCARGA = 7;
    public static final int DIAS_ENTRE_AJUSTES = 14;
    public static final int DIAS_CADUCIDAD = 7;
    public static final int MINUTOS_CARDIO = 25;

    static final String PERDER = "PERDER_PESO";
    static final String GANAR = "GANAR_MASA";
    static final String MANTENER_PESO = "MANTENER_PESO";
    static final String CONDICION = "MEJORAR_CONDICION";
    static final String RESISTENCIA = "MEJORAR_RESISTENCIA";

    static final String ESTANCADO = "ESTANCADO";
    static final String ADELANTADO = "ADELANTADO";
    static final String DEMASIADO_RAPIDO = "DEMASIADO_RAPIDO";

    /** Datos del usuario y del plan que la validacion de seguridad necesita. */
    public record Contexto(boolean masculino,
                           int caloriasActuales,
                           int gastoEstimado,
                           Double pesoObjetivo,
                           Double alturaM,
                           int diasPorSemana,
                           int minutosPorSesion) {

        public Contexto conPesoObjetivo(Double pesoObjetivoNuevo) {
            return new Contexto(masculino, caloriasActuales, gastoEstimado, pesoObjetivoNuevo, alturaM,
                    diasPorSemana, minutosPorSesion);
        }
    }

    private ReglasAjuste() {
    }

    /** Acciones que pueden proponerse; la primera es la regla por defecto. */
    public static List<AccionAjuste> permitidas(String objetivo, String estado, String direccion) {
        if (objetivo == null || estado == null) {
            return List.of();
        }
        return switch (objetivo) {
            case PERDER -> switch (estado) {
                case ESTANCADO -> List.of(REDUCIR_CALORIAS, AGREGAR_CARDIO, AUMENTAR_VOLUMEN);
                case ADELANTADO -> List.of(MANTENER);
                case DEMASIADO_RAPIDO -> List.of(AUMENTAR_CALORIAS);
                default -> List.of();
            };
            case GANAR -> switch (estado) {
                case ESTANCADO -> List.of(AUMENTAR_CALORIAS, AUMENTAR_VOLUMEN);
                case ADELANTADO -> List.of(MANTENER, SEMANA_DESCARGA);
                default -> List.of();
            };
            case CONDICION, RESISTENCIA -> switch (estado) {
                case ESTANCADO -> List.of(AUMENTAR_VOLUMEN, AGREGAR_CARDIO, SEMANA_DESCARGA);
                case ADELANTADO -> List.of(MANTENER);
                default -> List.of();
            };
            case MANTENER_PESO -> {
                if (!ESTANCADO.equals(estado)) {
                    yield List.of();
                }
                yield "SUBE".equals(direccion) ? List.of(REDUCIR_CALORIAS)
                        : "BAJA".equals(direccion) ? List.of(AUMENTAR_CALORIAS) : List.of();
            }
            default -> List.of();
        };
    }

    /** Variacion de calorias diarias que propone la accion (0 si no toca las calorias). */
    public static int deltaCalorias(AccionAjuste accion) {
        return switch (accion) {
            case REDUCIR_CALORIAS -> -DELTA_CALORIAS;
            case AUMENTAR_CALORIAS -> DELTA_CALORIAS;
            default -> 0;
        };
    }

    /**
     * Motivo por el que la accion viola una regla de seguridad, o null si es segura.
     * Reglas: calorias nunca bajo el minimo por sexo; balance maximo de 600 kcal frente al gasto;
     * el peso objetivo deja un IMC de 18,5 o mas; cardio solo si cabe en la disponibilidad.
     */
    public static String violacion(AccionAjuste accion, Contexto c) {
        if (accion == MANTENER) {
            return null;
        }
        if (deltaCalorias(accion) != 0) {
            int nuevas = c.caloriasActuales() + deltaCalorias(accion);
            if (nuevas < ReglasSeguridadNutricion.caloriasMinimas(c.masculino())) {
                return "las calorias quedarian por debajo del minimo seguro";
            }
            int balance = Math.abs(c.gastoEstimado() - nuevas);
            if (!ReglasSeguridadNutricion.balanceSeguro(balance)) {
                return "el balance energetico superaria 600 kcal";
            }
        }
        if (accion == AGREGAR_CARDIO && (c.diasPorSemana() >= 7 || c.minutosPorSesion() < MINUTOS_CARDIO)) {
            return "no hay disponibilidad para una sesion de cardio";
        }
        if (c.pesoObjetivo() != null && c.alturaM() != null
                && !ReglasSeguridadNutricion.imcObjetivoSeguro(c.pesoObjetivo(), c.alturaM())) {
            return "el peso objetivo dejaria un IMC menor a 18,5";
        }
        return null;
    }

    /** Frase para el usuario, en espanol sencillo. */
    public static String textoAccion(AccionAjuste accion) {
        return switch (accion) {
            case REDUCIR_CALORIAS -> "bajar 150 kcal al día";
            case AUMENTAR_CALORIAS -> "subir 150 kcal al día";
            case AGREGAR_CARDIO -> "añadir una sesión de cardio de 25 minutos";
            case AUMENTAR_VOLUMEN -> "aumentar un 10 % las repeticiones de tu rutina";
            case SEMANA_DESCARGA -> "hacer una semana más ligera (30 % menos de volumen)";
            case MANTENER -> "mantener tu plan";
        };
    }

    /** Razon para el usuario segun el objetivo: en mantener peso se habla de la referencia, no del ritmo. */
    public static String razonDe(String objetivo, String estado, AccionAjuste accion) {
        if (MANTENER_PESO.equals(objetivo)) {
            return "Tu peso se aleja de tu referencia; te proponemos " + textoAccion(accion) + ".";
        }
        return razon(estado, accion);
    }

    public static String razon(String estado, AccionAjuste accion) {
        String propuesta = "te proponemos " + textoAccion(accion) + ".";
        return switch (estado) {
            case ESTANCADO -> "Tu progreso va por debajo del ritmo esperado; " + propuesta;
            case ADELANTADO -> "Vas más rápido de lo previsto; " + propuesta;
            case DEMASIADO_RAPIDO -> "Estás bajando de peso más rápido de lo recomendado; por tu salud "
                    + "te proponemos " + textoAccion(accion) + ".";
            default -> "Tu peso se aleja de tu referencia; " + propuesta;
        };
    }
}
