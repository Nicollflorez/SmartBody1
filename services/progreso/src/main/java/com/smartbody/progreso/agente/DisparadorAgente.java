package com.smartbody.progreso.agente;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Ejecuta al agente en segundo plano despues de confirmar la medida. Asi la respuesta al usuario
 * nunca espera al agente ni se ve afectada si el agente falla.
 */
@Component
public class DisparadorAgente {

    private final AgenteProgresoServicio servicio;

    public DisparadorAgente(AgenteProgresoServicio servicio) {
        this.servicio = servicio;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void alRegistrarMedida(EventoMedidaRegistrada evento) {
        servicio.ejecutarPara(evento.usuarioId());
    }
}
