package com.smartbody.planes.agente;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static com.smartbody.planes.agente.AccionAjuste.AGREGAR_CARDIO;
import static com.smartbody.planes.agente.AccionAjuste.AUMENTAR_VOLUMEN;
import static com.smartbody.planes.agente.AccionAjuste.MANTENER;
import static com.smartbody.planes.agente.AccionAjuste.REDUCIR_CALORIAS;
import static org.assertj.core.api.Assertions.assertThat;

/** Epsilon-greedy con arranque en frio y azar sembrado. */
class PoliticaAjusteTest {

    private static final Map<AccionAjuste, PoliticaAjuste.Puntuacion> SIN_DATOS = Map.of();

    @Test
    void explotaLaAccionDeMayorRecompensaDelUsuario() {
        PoliticaAjuste politica = new PoliticaAjuste(new Random(42), 0.0);
        Map<AccionAjuste, PoliticaAjuste.Puntuacion> usuario = Map.of(
                REDUCIR_CALORIAS, new PoliticaAjuste.Puntuacion(0.4, 3),
                AGREGAR_CARDIO, new PoliticaAjuste.Puntuacion(0.9, 4));

        assertThat(politica.elegir(List.of(REDUCIR_CALORIAS, AGREGAR_CARDIO), usuario, SIN_DATOS))
                .isEqualTo(AGREGAR_CARDIO);
    }

    @Test
    void conMenosDeDosResultadosUsaElPromedioGlobalDelObjetivo() {
        PoliticaAjuste politica = new PoliticaAjuste(new Random(42), 0.0);
        // El usuario tiene un solo resultado para REDUCIR: se ignora y manda el promedio global.
        Map<AccionAjuste, PoliticaAjuste.Puntuacion> usuario = Map.of(
                REDUCIR_CALORIAS, new PoliticaAjuste.Puntuacion(0.1, 1));
        Map<AccionAjuste, PoliticaAjuste.Puntuacion> global = Map.of(
                REDUCIR_CALORIAS, new PoliticaAjuste.Puntuacion(0.8, 50),
                AGREGAR_CARDIO, new PoliticaAjuste.Puntuacion(0.4, 50));

        assertThat(politica.elegir(List.of(REDUCIR_CALORIAS, AGREGAR_CARDIO), usuario, global))
                .isEqualTo(REDUCIR_CALORIAS);
    }

    @Test
    void sinNingunDatoAplicaLaReglaPorDefecto() {
        PoliticaAjuste politica = new PoliticaAjuste(new Random(42), 0.0);

        assertThat(politica.elegir(List.of(AUMENTAR_VOLUMEN, AGREGAR_CARDIO), SIN_DATOS, SIN_DATOS))
                .isEqualTo(AUMENTAR_VOLUMEN);
    }

    @Test
    void sinAccionesSegurasLaDecisionEsMantener() {
        PoliticaAjuste politica = new PoliticaAjuste(new Random(42), 0.3);

        assertThat(politica.elegir(List.of(), SIN_DATOS, SIN_DATOS)).isEqualTo(MANTENER);
    }

    @Test
    void laExploracionEsReproducibleConLaMismaSemilla() {
        List<AccionAjuste> candidatas = List.of(REDUCIR_CALORIAS, AGREGAR_CARDIO, AUMENTAR_VOLUMEN);
        PoliticaAjuste primera = new PoliticaAjuste(new Random(7), 1.0);
        PoliticaAjuste segunda = new PoliticaAjuste(new Random(7), 1.0);

        for (int i = 0; i < 20; i++) {
            AccionAjuste a = primera.elegir(candidatas, SIN_DATOS, SIN_DATOS);
            assertThat(a).isIn(candidatas);
            assertThat(segunda.elegir(candidatas, SIN_DATOS, SIN_DATOS)).isEqualTo(a);
        }
    }
}
