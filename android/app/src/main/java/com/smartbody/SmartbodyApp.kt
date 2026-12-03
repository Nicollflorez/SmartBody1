package com.smartbody

import android.app.Application
import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.smartbody.notificaciones.AvisosWorker
import java.util.concurrent.TimeUnit

class SmartbodyApp : Application() {

    val contenedor: Contenedor by lazy { Contenedor(this) }

    override fun onCreate() {
        super.onCreate()
        // RF11: el canal debe existir antes de publicar cualquier notificacion.
        contenedor.notificadorRutina.crearCanal()
        programarAvisos()
    }

    /**
     * Revisa cada 15 minutos (minimo de Android) si hay avisos nuevos del servidor. Es unica: si ya existe
     * no se duplica. Sin sesion iniciada la tarea no hace nada.
     */
    private fun programarAvisos() {
        val restricciones = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val tarea = PeriodicWorkRequestBuilder<AvisosWorker>(15, TimeUnit.MINUTES)
            .setConstraints(restricciones)
            .build()
        WorkManager.getInstance(this)
            .enqueueUniquePeriodicWork(TAREA_AVISOS, ExistingPeriodicWorkPolicy.KEEP, tarea)
    }

    private companion object {
        const val TAREA_AVISOS = "avisos_smartbody"
    }
}

/** Acceso al contenedor desde cualquier pantalla Compose. */
val Context.contenedor: Contenedor
    get() = (applicationContext as SmartbodyApp).contenedor
