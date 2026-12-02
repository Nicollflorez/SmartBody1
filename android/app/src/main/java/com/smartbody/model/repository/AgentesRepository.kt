package com.smartbody.model.repository

import com.smartbody.model.dto.AjusteDto
import com.smartbody.model.dto.SesionDto
import com.smartbody.model.dto.SesionRequest
import com.smartbody.network.ApiService

/** Ajustes propuestos por el agente de planes y sesiones completadas (adherencia medida). */
class AgentesRepository(private val api: ApiService) {

    suspend fun pendientes(): Resultado<List<AjusteDto>> =
        ejecutarPeticion { api.ajustesPendientes() }

    suspend fun aceptar(id: Long): Resultado<AjusteDto> =
        ejecutarPeticion { api.aceptarAjuste(id) }

    suspend fun rechazar(id: Long): Resultado<AjusteDto> =
        ejecutarPeticion { api.rechazarAjuste(id) }

    suspend fun marcarSesion(rutinaId: Long, diaRutina: Int): Resultado<SesionDto> =
        ejecutarPeticion { api.marcarSesion(SesionRequest(rutinaId, diaRutina)) }

    suspend fun historialSesiones(): Resultado<List<SesionDto>> =
        ejecutarPeticion { api.historialSesiones() }
}
