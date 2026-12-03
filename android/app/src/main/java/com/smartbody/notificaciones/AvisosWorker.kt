package com.smartbody.notificaciones

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.smartbody.contenedor
import com.smartbody.model.repository.Resultado

/**
 * Tarea periodica en segundo plano: pide al servidor los avisos nuevos (peso, objetivo, ajustes, rutina y plan)
 * y los muestra como notificaciones del sistema, aunque la app este cerrada.
 * Sin sesion no hace nada; si el servidor no responde, lo reintenta mas tarde.
 */
class AvisosWorker(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {

    override suspend fun doWork(): Result {
        val contenedor = applicationContext.contenedor
        if (!contenedor.tokenManager.haySesion()) return Result.success()
        return when (val pendientes = contenedor.notificacionesRepository.pendientesDeEntregar()) {
            is Resultado.Exito -> {
                pendientes.datos.forEach { aviso ->
                    contenedor.notificadorRutina.mostrarAviso(aviso.id, aviso.titulo, aviso.mensaje)
                }
                Result.success()
            }
            is Resultado.Error -> if (pendientes.codigo == 401) Result.success() else Result.retry()
        }
    }
}
