package com.smartbody.progreso.agente;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Formulas y umbrales del agente de progreso: funciones puras, sin base de datos. */
class ReglasAgenteTest {

    @Test
    void ritmosDePerderPesoSonPositivosCuandoBaja() {
        // Inicial 80 kg, objetivo 70 kg en 10 semanas: ritmo esperado 1 kg/sem.
        // Tras 4 semanas pesa 78 kg: ha bajado 2 kg, ritmo real 0,5 kg/sem.
        assertThat(ReglasAgente.ritmoEsperado(80, 70, 10)).isEqualTo(1.0);
        assertThat(ReglasAgente.ritmoReal(ReglasAgente.PERDER_PESO, 80, 78, 4)).isEqualTo(0.5);
        assertThat(ReglasAgente.ratio(0.5, 1.0)).isEqualTo(0.5);
    }

    @Test
    void enGanarMasaLosSignosSeInvierten() {
        // Inicial 60 kg, objetivo 66 kg en 12 semanas: esperado 0,5 kg/sem.
        assertThat(ReglasAgente.ritmoReal(ReglasAgente.GANAR_MASA, 60, 61.5, 3)).isEqualTo(0.5);
        // Si pierde peso en ganancia, el ritmo real es negativo.
        assertThat(ReglasAgente.ritmoReal(ReglasAgente.GANAR_MASA, 60, 58, 3)).isNegative();
    }

    @Test
    void losLimitesDelEstadoSonLosDeLaEspecificacion() {
        assertThat(ReglasAgente.clasificar("PERDER_PESO", 1.51, 1.0, 0)).isEqualTo(EstadoAgente.DEMASIADO_RAPIDO);
        assertThat(ReglasAgente.clasificar("PERDER_PESO", 1.5, 1.0, 0)).isEqualTo(EstadoAgente.ADELANTADO);
        assertThat(ReglasAgente.clasificar("PERDER_PESO", 1.16, 1.0, 0)).isEqualTo(EstadoAgente.ADELANTADO);
        assertThat(ReglasAgente.clasificar("PERDER_PESO", 1.15, 1.0, 0)).isEqualTo(EstadoAgente.EN_RITMO);
        assertThat(ReglasAgente.clasificar("PERDER_PESO", 0.85, 1.0, 0)).isEqualTo(EstadoAgente.EN_RITMO);
        assertThat(ReglasAgente.clasificar("PERDER_PESO", 0.84, 1.0, 0)).isEqualTo(EstadoAgente.ESTANCADO);
    }

    @Test
    void bajaAdherenciaRequiereAdherenciaBajaYRitmoBajo() {
        assertThat(ReglasAgente.clasificar("PERDER_PESO", 0.5, 0.4, 0)).isEqualTo(EstadoAgente.BAJA_ADHERENCIA);
        // Con ritmo en linea, una adherencia baja no cambia el estado.
        assertThat(ReglasAgente.clasificar("PERDER_PESO", 1.0, 0.4, 0)).isEqualTo(EstadoAgente.EN_RITMO);
    }

    @Test
    void mantenerPesoUsaLaDesviacionEnKilos() {
        assertThat(ReglasAgente.clasificar("MANTENER_PESO", 1, 1, 0.5)).isEqualTo(EstadoAgente.EN_RITMO);
        assertThat(ReglasAgente.clasificar("MANTENER_PESO", 1, 1, 2.0)).isEqualTo(EstadoAgente.ESTANCADO);
        assertThat(ReglasAgente.direccionMantener(2.0)).isEqualTo("SUBE");
        assertThat(ReglasAgente.direccionMantener(-2.0)).isEqualTo("BAJA");
        assertThat(ReglasAgente.direccionMantener(0.5)).isNull();
    }

    @Test
    void enGanarMasaUnRitmoMuyAltoEsAdelantado() {
        assertThat(ReglasAgente.clasificar("GANAR_MASA", 1.8, 1.0, 0)).isEqualTo(EstadoAgente.ADELANTADO);
        assertThat(ReglasAgente.clasificar("PERDER_PESO", 1.8, 1.0, 0)).isEqualTo(EstadoAgente.DEMASIADO_RAPIDO);
    }

    @Test
    void elFactorSeActualizaConMediaMovilYSeRecorta() {
        // 0,7 * 1,0 + 0,3 * 0,5 = 0,85
        assertThat(ReglasAgente.actualizarFactor(1.0, 0.5)).isCloseTo(0.85, within(1e-9));
        // 0,7 * 0,5 + 0,3 * 0,0 = 0,35 -> se recorta al minimo 0,5
        assertThat(ReglasAgente.actualizarFactor(0.5, 0.0)).isEqualTo(0.5);
        // 0,7 * 2,0 + 0,3 * 5,0 = 2,9 -> se recorta al maximo 2,0
        assertThat(ReglasAgente.actualizarFactor(2.0, 5.0)).isEqualTo(2.0);
    }

    @Test
    void lasSemanasAjustadasSeAlargan() {
        assertThat(ReglasAgente.semanasAjustadas(12, 0.5)).isEqualTo(24.0);
        assertThat(ReglasAgente.semanasAjustadas(12, 1.0)).isEqualTo(12.0);
    }

    @Test
    void laRecompensaDeUnAjusteCoincideConLaMetaYDecaeConElError() {
        assertThat(ReglasAgente.recompensaAjuste(0.5, 0.5)).isEqualTo(1.0);
        assertThat(ReglasAgente.recompensaAjuste(0.75, 0.5)).isEqualTo(0.5);
        // Un error del doble de la meta o mas da 0, nunca negativo.
        assertThat(ReglasAgente.recompensaAjuste(0.0, 0.5)).isEqualTo(0.0);
        assertThat(ReglasAgente.recompensaAjuste(-1.0, 0.5)).isEqualTo(0.0);
    }

    @Test
    void laRecompensaDeMantenerPesoDependeDeLaDesviacion() {
        assertThat(ReglasAgente.recompensaMantener(0)).isEqualTo(1.0);
        assertThat(ReglasAgente.recompensaMantener(1)).isEqualTo(0.5);
        assertThat(ReglasAgente.recompensaMantener(2)).isEqualTo(0.0);
    }

    @Test
    void laRecompensaUsaElCalculoDelObjetivo() {
        // Perder: de 80 a 79 kg en 2 semanas = 0,5 kg/sem; meta 1,0 kg/sem -> 0,5
        double perder = ReglasAgente.recompensa("PERDER_PESO", 80, 79, 2, 1.0, 80);
        assertThat(perder).isCloseTo(0.5, within(1e-9));
        // Mantener: 1 kg de desviacion -> 0,5
        assertThat(ReglasAgente.recompensa("MANTENER_PESO", 80, 81, 2, 0, 80)).isCloseTo(0.5, within(1e-9));
    }

    @Test
    void lasSemanasSeCalculanEntreDosInstantes() {
        LocalDateTime desde = LocalDateTime.of(2026, 1, 1, 0, 0);
        assertThat(ReglasAgente.semanas(desde, desde.plusDays(14))).isCloseTo(2.0, within(1e-9));
    }
}
