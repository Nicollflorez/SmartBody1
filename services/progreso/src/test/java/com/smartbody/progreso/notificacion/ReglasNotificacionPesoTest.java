package com.smartbody.progreso.notificacion;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Avisos de peso: bajar, subir, objetivo alcanzado sin repetirlo, y los casos sin aviso. */
class ReglasNotificacionPesoTest {

    @Test
    void bajarPesoAvisaQueEstasMasCercaDelObjetivo() {
        List<ReglasNotificacionPeso.Aviso> avisos =
                ReglasNotificacionPeso.avisosDePeso("PERDER_PESO", 62.0, 61.0, 58.0, false);

        assertThat(avisos).hasSize(1);
        assertThat(avisos.get(0).tipo()).isEqualTo("PESO_BAJO");
        assertThat(avisos.get(0).titulo()).isEqualTo("¡Has bajado de peso!");
        assertThat(avisos.get(0).mensaje()).contains("Bajaste 1,0 kg").contains("Te faltan 3,0 kg");
    }

    @Test
    void alcanzarElObjetivoAvisaUnaVezConFelicitacion() {
        List<ReglasNotificacionPeso.Aviso> avisos =
                ReglasNotificacionPeso.avisosDePeso("PERDER_PESO", 59.0, 58.0, 58.0, false);

        assertThat(avisos).extracting(ReglasNotificacionPeso.Aviso::tipo)
                .containsExactly("OBJETIVO_ALCANZADO", "PESO_BAJO");
        assertThat(avisos.get(0).mensaje()).contains("Felicidades");
        assertThat(avisos.get(1).mensaje()).doesNotContain("Te faltan");
    }

    @Test
    void siYaSeAvisoElObjetivoNoSeRepite() {
        List<ReglasNotificacionPeso.Aviso> avisos =
                ReglasNotificacionPeso.avisosDePeso("PERDER_PESO", 58.5, 58.0, 58.0, true);

        assertThat(avisos).extracting(ReglasNotificacionPeso.Aviso::tipo).containsExactly("PESO_BAJO");
    }

    @Test
    void subirPesoAvisaConUnaSugerenciaSinCulparAlUsuario() {
        List<ReglasNotificacionPeso.Aviso> avisos =
                ReglasNotificacionPeso.avisosDePeso("PERDER_PESO", 62.0, 63.5, 58.0, false);

        assertThat(avisos).hasSize(1);
        assertThat(avisos.get(0).tipo()).isEqualTo("PESO_SUBIO");
        assertThat(avisos.get(0).mensaje()).contains("Subiste 1,5 kg").contains("Revisa las sugerencias");
    }

    @Test
    void enGanarMasaSubirEsLoQueSeCelebra() {
        List<ReglasNotificacionPeso.Aviso> avisos =
                ReglasNotificacionPeso.avisosDePeso("GANAR_MASA", 60.0, 61.0, 66.0, false);

        assertThat(avisos.get(0).tipo()).isEqualTo("PESO_SUBIO");
        assertThat(avisos.get(0).titulo()).isEqualTo("¡Has subido de peso!");
    }

    @Test
    void cambiosPequenosYPrimeraMedidaNoGeneranAviso() {
        assertThat(ReglasNotificacionPeso.avisosDePeso("PERDER_PESO", 62.0, 61.95, 58.0, false)).isEmpty();
        assertThat(ReglasNotificacionPeso.avisosDePeso("PERDER_PESO", null, 62.0, 58.0, false)).isEmpty();
    }

    @Test
    void mantenerPesoNoTieneAvisoDePeso() {
        assertThat(ReglasNotificacionPeso.avisosDePeso("MANTENER_PESO", 62.0, 65.0, null, false)).isEmpty();
    }
}
