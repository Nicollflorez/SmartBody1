package com.smartbody.presenter.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartbody.model.dto.AjusteDto
import com.smartbody.model.dto.ResumenDto
import com.smartbody.model.repository.AgentesRepository
import com.smartbody.model.repository.PerfilRepository
import com.smartbody.model.repository.Resultado
import com.smartbody.notificaciones.NotificadorRutina
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DashboardUiState(
    val cargando: Boolean = true,
    val resumen: ResumenDto? = null,
    val foto: ByteArray? = null,
    val mensajeError: String? = null,
    /** Ajuste propuesto por el agente de planes que el usuario debe decidir, si lo hay. */
    val ajustePendiente: AjusteDto? = null,
    val resolviendoAjuste: Boolean = false
) {
    /** Solo tiene sentido pedir el permiso de notificaciones cuando hay una rutina que recordar. */
    val tieneRutina: Boolean get() = resumen?.rutinaActivaId != null
}

/** Presenter de la pantalla de inicio: perfil, plan vigente, aviso de renovacion (RF11) y ajuste sugerido. */
class DashboardPresenter(
    private val perfilRepository: PerfilRepository,
    private val notificadorRutina: NotificadorRutina,
    private val agentesRepository: AgentesRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(DashboardUiState())
    val estado: StateFlow<DashboardUiState> = _estado.asStateFlow()

    fun cargar() {
        _estado.update { it.copy(cargando = it.resumen == null, mensajeError = null) }
        viewModelScope.launch {
            val foto = async { perfilRepository.foto() }
            val ajustes = async { agentesRepository.pendientes() }
            (ajustes.await() as? Resultado.Exito<List<AjusteDto>>)?.let { a ->
                _estado.update { it.copy(ajustePendiente = a.datos.firstOrNull()) }
            }
            when (val resultado = perfilRepository.resumen()) {
                is Resultado.Exito -> {
                    _estado.update { it.copy(cargando = false, resumen = resultado.datos) }
                    // RF11: la notificacion se sincroniza con la rutina vigente cada vez que se abre el inicio.
                    notificadorRutina.programar(resultado.datos.diasDesdeRutina)
                }
                is Resultado.Error -> _estado.update { it.copy(cargando = false, mensajeError = resultado.mensaje) }
            }
            // La foto es opcional: si falla, se muestra el logo.
            (foto.await() as? Resultado.Exito<ByteArray?>)?.let { f -> _estado.update { it.copy(foto = f.datos) } }
        }
    }

    fun debeSolicitarPermisoNotificaciones(): Boolean = notificadorRutina.debeSolicitarPermiso()

    fun permisoNotificacionesSolicitado() {
        notificadorRutina.marcarPermisoSolicitado()
    }

    fun mensajeMostrado() {
        _estado.update { it.copy(mensajeError = null) }
    }

    /** El usuario acepta el ajuste: el plan o la rutina cambian en el servidor. */
    fun aceptarAjuste() = resolverAjuste { agentesRepository.aceptar(it) }

    /** El usuario rechaza el ajuste: el agente aprende a no volver a proponer esa accion. */
    fun rechazarAjuste() = resolverAjuste { agentesRepository.rechazar(it) }

    private fun resolverAjuste(accion: suspend (Long) -> Resultado<AjusteDto>) {
        val ajuste = _estado.value.ajustePendiente ?: return
        _estado.update { it.copy(resolviendoAjuste = true, mensajeError = null) }
        viewModelScope.launch {
            when (val resultado = accion(ajuste.id)) {
                is Resultado.Exito -> _estado.update { it.copy(resolviendoAjuste = false, ajustePendiente = null) }
                is Resultado.Error -> _estado.update {
                    it.copy(resolviendoAjuste = false, mensajeError = resultado.mensaje)
                }
            }
        }
    }
}
