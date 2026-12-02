package com.smartbody.planes.agente;

/** Recompensa que progreso calcula 14 dias despues de un ajuste: POST /internal/agentes/planes/recompensa. */
public record RecompensaRecibida(String mensajeId, Long usuarioId, Long ajusteId, double recompensa) {
}
