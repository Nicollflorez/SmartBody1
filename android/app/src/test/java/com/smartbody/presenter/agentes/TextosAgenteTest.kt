package com.smartbody.presenter.agentes

import com.smartbody.model.dto.SesionDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Textos y calculos de los agentes adaptativos (funciones puras). */
class TextosAgenteTest {

    private fun sesion(fecha: String, dia: Int = 1) = SesionDto(1, 3, dia, fecha)

    @Test
    fun cadaEstadoTieneUnMensajeEnEspanolSencillo() {
        assertEquals("Tu progreso va más lento de lo previsto.", TextosAgente.estadoAmigable("ESTANCADO"))
        assertEquals("Vas en el ritmo esperado.", TextosAgente.estadoAmigable("EN_RITMO"))
        assertEquals("Vas más rápido de lo previsto. ¡Buen trabajo!", TextosAgente.estadoAmigable("ADELANTADO"))
        assertEquals("Aún no hay suficientes datos para valorar tu progreso.", TextosAgente.estadoAmigable(null))
    }

    @Test
    fun laAdherenciaEsSesionesFrenteAlasPlanificadasEnDosSemanas() {
        // 4 dias por semana -> 8 sesiones planificadas en 14 dias. Hizo 4: 50 %.
        assertEquals(50, TextosAgente.adherenciaPorcentaje(4, 4))
        // Nunca pasa de 100 %, aunque marque mas sesiones de las planificadas.
        assertEquals(100, TextosAgente.adherenciaPorcentaje(12, 4))
        assertNull(TextosAgente.adherenciaPorcentaje(3, 0))
    }

    @Test
    fun soloCuentanLasSesionesDeLasUltimasDosSemanas() {
        val hoy = LocalDate.of(2026, 12, 2)
        val historial = listOf(
            sesion("2026-12-02"),   // hoy
            sesion("2026-11-19"),   // hace 13 dias: dentro de la ventana
            sesion("2026-11-18"),   // hace 14 dias: fuera
            sesion("2026-12-05"),   // futura: no cuenta
            sesion("no-es-fecha")   // fecha invalida: no cuenta
        )

        assertEquals(2, TextosAgente.sesionesEnVentana(historial, hoy))
    }

    @Test
    fun elDiaDeHoyRepartelosDiasDeLaRutinaEnElCalendario() {
        // Rutina de dias 1,3,5: lunes -> dia 1, martes -> dia 3, miercoles -> dia 5, jueves -> dia 1 otra vez.
        assertEquals(1, TextosAgente.diaDeHoy(listOf(1, 3, 5), LocalDate.of(2026, 11, 30)))  // lunes
        assertEquals(5, TextosAgente.diaDeHoy(listOf(1, 3, 5), LocalDate.of(2026, 12, 2)))   // miercoles
        assertEquals(1, TextosAgente.diaDeHoy(listOf(1, 3, 5), LocalDate.of(2026, 12, 3)))   // jueves
        assertNull(TextosAgente.diaDeHoy(emptyList(), LocalDate.of(2026, 12, 2)))
    }

    @Test
    fun cadaAccionDelAjusteTieneUnTituloClaro() {
        assertEquals("Bajar 150 kcal al día", TextosAgente.tituloAjuste("REDUCIR_CALORIAS"))
        assertEquals("Semana más ligera", TextosAgente.tituloAjuste("SEMANA_DESCARGA"))
        assertEquals("Mantener tu plan", TextosAgente.tituloAjuste("MANTENER"))
    }
}
