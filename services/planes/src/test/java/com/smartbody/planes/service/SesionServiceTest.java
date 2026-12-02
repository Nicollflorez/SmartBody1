package com.smartbody.planes.service;

import com.smartbody.comun.error.ApiException;
import com.smartbody.planes.entity.Rutina;
import com.smartbody.planes.entity.RutinaEjercicio;
import com.smartbody.planes.repository.RutinaRepository;
import com.smartbody.planes.repository.SesionCompletadaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Adherencia medida: una sesion por dia y solo de la rutina propia del usuario. */
class SesionServiceTest {

    private static final long USUARIO = 4L;
    private RutinaRepository rutinas;
    private SesionCompletadaRepository sesiones;
    private SesionService servicio;

    @BeforeEach
    void preparar() {
        rutinas = mock(RutinaRepository.class);
        sesiones = mock(SesionCompletadaRepository.class);
        servicio = new SesionService(rutinas, sesiones);
        when(sesiones.save(any())).thenAnswer(l -> l.getArgument(0));
    }

    @Test
    void marcaUnaSesionDeLaRutinaPropia() {
        when(rutinas.findByIdAndUsuarioId(3L, USUARIO)).thenReturn(Optional.of(rutinaDeDias(3)));

        var respuesta = servicio.registrar(USUARIO, 3L, 1);

        assertThat(respuesta.diaRutina()).isEqualTo(1);
        assertThat(respuesta.fecha()).isEqualTo(LocalDate.now());
    }

    @Test
    void noSePuedeMarcarDosVecesElMismoDia() {
        when(rutinas.findByIdAndUsuarioId(3L, USUARIO)).thenReturn(Optional.of(rutinaDeDias(3)));
        when(sesiones.existsByUsuarioIdAndRutinaIdAndDiaRutinaAndFecha(eq(USUARIO), eq(3L), eq(1), any()))
                .thenReturn(true);

        assertThatThrownBy(() -> servicio.registrar(USUARIO, 3L, 1))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Ya marcaste");
    }

    @Test
    void unDiaQueNoExisteEnLaRutinaSeRechaza() {
        when(rutinas.findByIdAndUsuarioId(3L, USUARIO)).thenReturn(Optional.of(rutinaDeDias(3)));

        assertThatThrownBy(() -> servicio.registrar(USUARIO, 3L, 6))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("no pertenece a esta rutina");
    }

    @Test
    void unaRutinaAjenaRespondeComoInexistente() {
        when(rutinas.findByIdAndUsuarioId(3L, 99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.registrar(99L, 3L, 1))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("No se encontró la rutina");
    }

    private static Rutina rutinaDeDias(int dias) {
        Rutina rutina = new Rutina();
        ReflectionTestUtils.setField(rutina, "id", 3L);
        for (int dia = 1; dia <= dias; dia++) {
            RutinaEjercicio item = new RutinaEjercicio();
            item.setDiaNumero(dia);
            item.setSeries(3);
            item.setDescansoSeg(60);
            rutina.agregarEjercicio(item);
        }
        return rutina;
    }
}
