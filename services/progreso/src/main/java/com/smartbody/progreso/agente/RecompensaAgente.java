package com.smartbody.progreso.agente;

/** Mensaje de progreso a planes con la recompensa de un ajuste: POST /internal/agentes/planes/recompensa. */
public record RecompensaAgente(String mensajeId, Long usuarioId, Long ajusteId, double recompensa) {
}
