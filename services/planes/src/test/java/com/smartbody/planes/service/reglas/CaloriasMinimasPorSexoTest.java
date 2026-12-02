package com.smartbody.planes.service.reglas;

import com.smartbody.planes.entity.Sexo;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** El plan nunca baja del minimo seguro: 1.500 kcal para hombres y 1.200 para mujeres u otras opciones. */
class CaloriasMinimasPorSexoTest {

    private final GeneradorPlanNutricionalPorReglas generador = new GeneradorPlanNutricionalPorReglas();

    private static SolicitudNutricion pequena(Sexo sexo) {
        // Persona pequena y mayor: la formula daria menos calorias que el minimo.
        return new SolicitudNutricion("PERDER_PESO", sexo, 60, 40, 150, 2, 30, Set.of(), Set.of());
    }

    @Test
    void hombresNoBajanDe1500() {
        assertThat(generador.caloriasObjetivo(pequena(Sexo.MASCULINO))).isEqualTo(1500);
    }

    @Test
    void mujeresNoBajanDe1200() {
        assertThat(generador.caloriasObjetivo(pequena(Sexo.FEMENINO))).isEqualTo(1200);
    }

    @Test
    void elGastoEstimadoNoIncluyeElAjusteDelObjetivo() {
        SolicitudNutricion s = new SolicitudNutricion("PERDER_PESO", Sexo.MASCULINO, 30, 80, 180, 3, 45, Set.of(), Set.of());

        // Mifflin con actividad 1,55 (3 dias): gasto > calorias del plan de perdida (ajuste 0,85).
        assertThat(generador.gastoEstimado(s)).isGreaterThan(generador.caloriasObjetivo(s));
    }
}
