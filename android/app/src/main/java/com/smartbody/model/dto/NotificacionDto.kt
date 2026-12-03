package com.smartbody.model.dto

/** Aviso para el usuario: peso, objetivo, ajustes, rutina y plan (GET /api/notificaciones/pendientes-dispositivo). */
data class NotificacionDto(
    val id: Long,
    val tipo: String,
    val titulo: String,
    val mensaje: String,
    val creadaEn: String?,
    val leida: Boolean
)
