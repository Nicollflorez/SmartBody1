package com.smartbody.model.repository

import com.smartbody.model.dto.NotificacionDto
import com.smartbody.network.ApiService

/** Avisos del usuario que la app aun no ha mostrado en el celular. */
class NotificacionesRepository(private val api: ApiService) {

    /** Al devolverlos, el servidor los marca como entregados: cada aviso aparece una sola vez. */
    suspend fun pendientesDeEntregar(): Resultado<List<NotificacionDto>> =
        ejecutarPeticion { api.pendientesDispositivo() }
}
