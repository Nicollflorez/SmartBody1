package com.smartbody.comun.agente;

import java.util.function.Supplier;

/**
 * Envio de mensajes entre agentes con reintentos: 3 intentos en total, con una espera creciente
 * de 1 s y luego 3 s entre ellos. Si todos fallan se lanza la ultima excepcion, y quien llama
 * la registra como FALLIDO sin afectar al flujo del usuario.
 */
public final class ReintentoMensaje {

    public static final int INTENTOS = 3;
    private static final long[] ESPERAS_MS = {1000L, 3000L};

    /** Espera entre intentos; separada para poder probarla sin dormir de verdad. */
    @FunctionalInterface
    public interface Espera {
        void dormir(long milisegundos) throws InterruptedException;
    }

    private ReintentoMensaje() {
    }

    public static <T> T conReintentos(Supplier<T> envio, Espera espera) {
        RuntimeException ultima = null;
        for (int intento = 0; intento < INTENTOS; intento++) {
            try {
                return envio.get();
            } catch (RuntimeException e) {
                ultima = e;
                if (intento < INTENTOS - 1) {
                    dormir(espera, ESPERAS_MS[intento]);
                }
            }
        }
        throw ultima;
    }

    private static void dormir(Espera espera, long ms) {
        try {
            espera.dormir(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Envio interrumpido", e);
        }
    }
}
