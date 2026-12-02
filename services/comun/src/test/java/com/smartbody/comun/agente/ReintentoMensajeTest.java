package com.smartbody.comun.agente;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Reintentos de los mensajes entre agentes: 3 intentos y esperas crecientes de 1 s y 3 s. */
class ReintentoMensajeTest {

    @Test
    void devuelveElResultadoAlPrimerIntentoCuandoTodoVaBien() {
        List<Long> esperas = new ArrayList<>();

        String resultado = ReintentoMensaje.conReintentos(() -> "ok", esperas::add);

        assertThat(resultado).isEqualTo("ok");
        assertThat(esperas).isEmpty();
    }

    @Test
    void reintentaTrasUnFalloYEspera1Segundo() {
        AtomicInteger llamadas = new AtomicInteger();
        List<Long> esperas = new ArrayList<>();

        String resultado = ReintentoMensaje.conReintentos(() -> {
            if (llamadas.incrementAndGet() == 1) {
                throw new IllegalStateException("red caida");
            }
            return "ok";
        }, esperas::add);

        assertThat(resultado).isEqualTo("ok");
        assertThat(llamadas.get()).isEqualTo(2);
        assertThat(esperas).containsExactly(1000L);
    }

    @Test
    void trasTresFallosLanzaLaUltimaExcepcionConEsperasCrecientes() {
        AtomicInteger llamadas = new AtomicInteger();
        List<Long> esperas = new ArrayList<>();

        assertThatThrownBy(() -> ReintentoMensaje.conReintentos(() -> {
            llamadas.incrementAndGet();
            throw new IllegalStateException("fallo " + llamadas.get());
        }, esperas::add))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("fallo 3");

        assertThat(llamadas.get()).isEqualTo(ReintentoMensaje.INTENTOS);
        assertThat(esperas).containsExactly(1000L, 3000L);
    }
}
