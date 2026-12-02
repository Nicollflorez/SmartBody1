package com.smartbody.planes.service;

import com.smartbody.planes.agente.AccionAjuste;
import com.smartbody.planes.entity.RutinaEjercicio;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Porcentajes de los ajustes de volumen: +10 % en subida y -30 % en la semana de descarga. */
class VersionadorRutinaCopiaTest {

    private static RutinaEjercicio ejercicio(int series, Integer repeticiones, Integer duracion) {
        RutinaEjercicio item = new RutinaEjercicio();
        item.setDiaNumero(1);
        item.setOrden(1);
        item.setSeries(series);
        item.setRepeticiones(repeticiones);
        item.setDuracionSeg(duracion);
        item.setDescansoSeg(60);
        return item;
    }

    @Test
    void aumentarVolumenSubeRepeticionesUnDiezPorCiento() {
        RutinaEjercicio copia = VersionadorRutina.copiar(ejercicio(3, 10, null), AccionAjuste.AUMENTAR_VOLUMEN);

        assertThat(copia.getRepeticiones()).isEqualTo(11);
        assertThat(copia.getSeries()).isEqualTo(3);
        assertThat(copia.getDuracionSeg()).isNull();
    }

    @Test
    void semanaDeDescargaBajaElVolumenUnTreintaPorCiento() {
        RutinaEjercicio copia = VersionadorRutina.copiar(ejercicio(3, 10, 60), AccionAjuste.SEMANA_DESCARGA);

        assertThat(copia.getSeries()).isEqualTo(2);
        assertThat(copia.getRepeticiones()).isEqualTo(7);
        assertThat(copia.getDuracionSeg()).isEqualTo(42);
    }

    @Test
    void laCopiaNoModificaLaVersionOriginal() {
        RutinaEjercicio original = ejercicio(3, 10, null);

        VersionadorRutina.copiar(original, AccionAjuste.SEMANA_DESCARGA);

        assertThat(original.getRepeticiones()).isEqualTo(10);
        assertThat(original.getSeries()).isEqualTo(3);
    }
}
