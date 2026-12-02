package com.smartbody.comun.nutricion;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Limites de seguridad compartidos: los mismos valores que ya aplicaba progreso. */
class ReglasSeguridadNutricionTest {

    @Test
    void elMinimoDeCaloriasDependeDelSexo() {
        assertThat(ReglasSeguridadNutricion.caloriasMinimas(true)).isEqualTo(1500);
        assertThat(ReglasSeguridadNutricion.caloriasMinimas(false)).isEqualTo(1200);
    }

    @Test
    void elPesoObjetivoNoPuedeDejarUnImcMenorDe185() {
        // 1,75 m: 58,5 kg -> IMC 19,1 (seguro); 55 kg -> IMC 17,96 (no seguro)
        assertThat(ReglasSeguridadNutricion.imcObjetivoSeguro(58.5, 1.75)).isTrue();
        assertThat(ReglasSeguridadNutricion.imcObjetivoSeguro(55.0, 1.75)).isFalse();
    }

    @Test
    void elBalanceMaximoSonSeiscientasKcal() {
        assertThat(ReglasSeguridadNutricion.balanceSeguro(600)).isTrue();
        assertThat(ReglasSeguridadNutricion.balanceSeguro(601)).isFalse();
    }
}
