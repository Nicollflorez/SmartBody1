package com.smartbody.progreso.agente;

/** Se publica tras guardar una medida (al confirmar la transaccion) para disparar al agente. */
public record EventoMedidaRegistrada(Long usuarioId) {
}
