package com.smartbody.presenter.agentes

import com.smartbody.model.dto.SesionDto
import java.time.LocalDate

/**
 * Textos y calculos de los agentes adaptativos para la app. Son funciones puras: se prueban sin
 * dispositivo. Todo el texto visible esta en espanol sencillo y es orientativo.
 */
object TextosAgente {

    /** Dias de la ventana de adherencia que usa el agente de progreso (14 dias). */
    const val DIAS_VENTANA_ADHERENCIA = 14

    /** Traduce el estado tecnico del agente a un mensaje para el usuario. */
    fun estadoAmigable(estado: String?): String = when (estado) {
        "DEMASIADO_RAPIDO" -> "Estás bajando de peso más rápido de lo recomendado. Cuida tu salud."
        "ADELANTADO" -> "Vas más rápido de lo previsto. ¡Buen trabajo!"
        "EN_RITMO" -> "Vas en el ritmo esperado."
        "ESTANCADO" -> "Tu progreso va más lento de lo previsto."
        "BAJA_ADHERENCIA" -> "Te ha costado seguir el plan esta semana."
        else -> "Aún no hay suficientes datos para valorar tu progreso."
    }

    /**
     * Porcentaje de sesiones completadas frente a las planificadas en 14 dias.
     * Devuelve null si la rutina no tiene dias (no hay nada que medir).
     */
    fun adherenciaPorcentaje(sesionesCompletadas: Int, diasPorSemana: Int): Int? {
        if (diasPorSemana <= 0) return null
        val planificadas = diasPorSemana * (DIAS_VENTANA_ADHERENCIA / 7)
        return minOf(100, (sesionesCompletadas * 100.0 / planificadas).toInt())
    }

    /** Sesiones completadas en la ventana de adherencia (las fechas llegan en formato ISO yyyy-MM-dd). */
    fun sesionesEnVentana(historial: List<SesionDto>, hoy: LocalDate): Int {
        val desde = hoy.minusDays(DIAS_VENTANA_ADHERENCIA.toLong() - 1)
        return historial.count { sesion ->
            runCatching { LocalDate.parse(sesion.fecha) }
                .map { !it.isBefore(desde) && !it.isAfter(hoy) }
                .getOrDefault(false)
        }
    }

    /**
     * Dia de la rutina que corresponde hoy: los dias de la semana se reparten entre los dias de la rutina.
     * Asi "marcar la sesion de hoy" apunta al dia que toca segun el calendario.
     */
    fun diaDeHoy(diasRutina: List<Int>, hoy: LocalDate): Int? {
        if (diasRutina.isEmpty()) return null
        val ordenados = diasRutina.sorted()
        val indice = (hoy.dayOfWeek.value - 1) % ordenados.size
        return ordenados[indice]
    }

    /** Etiqueta del tipo de ajuste para la tarjeta de Inicio. */
    fun tituloAjuste(accion: String): String = when (accion) {
        "REDUCIR_CALORIAS" -> "Bajar 150 kcal al día"
        "AUMENTAR_CALORIAS" -> "Subir 150 kcal al día"
        "AGREGAR_CARDIO" -> "Añadir una sesión de cardio"
        "AUMENTAR_VOLUMEN" -> "Subir un 10 % el volumen"
        "SEMANA_DESCARGA" -> "Semana más ligera"
        else -> "Mantener tu plan"
    }
}
