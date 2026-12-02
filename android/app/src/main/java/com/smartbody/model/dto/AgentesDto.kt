package com.smartbody.model.dto

/** Ajuste propuesto por el agente de planes (GET /api/ajustes/pendientes). */
data class AjusteDto(
    val id: Long,
    val accion: String,
    val razon: String,
    val estado: String,
    val creadoEn: String?,
    val resueltoEn: String?,
    val rutinaVersionNueva: Long?,
    val planVersionNuevo: Long?
)

/** Sesion de la rutina marcada como completada (adherencia medida). */
data class SesionDto(
    val id: Long,
    val rutinaId: Long,
    val diaRutina: Int,
    val fecha: String
)

data class SesionRequest(
    val rutinaId: Long,
    val diaRutina: Int
)
