package com.smartbody.presenter.routine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartbody.model.dto.RutinaDto
import com.smartbody.model.dto.SesionDto
import com.smartbody.model.repository.AgentesRepository
import com.smartbody.model.repository.Resultado
import com.smartbody.model.repository.RutinaRepository
import com.smartbody.presenter.agentes.TextosAgente
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RutinaUiState(
    val cargando: Boolean = true,
    val rutina: RutinaDto? = null,
    val sinRutina: Boolean = false,
    val diaSeleccionado: Int = 1,
    val mensajeError: String? = null,
    /** Dia de la rutina que corresponde hoy segun el calendario. */
    val diaDeHoy: Int? = null,
    val sesionHoyCompletada: Boolean = false,
    val marcandoSesion: Boolean = false
)

/** RF07 - consulta de la rutina vigente organizada por dias, y marcado de la sesion de hoy (adherencia). */
class RutinaPresenter(
    private val rutinaRepository: RutinaRepository,
    private val agentesRepository: AgentesRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(RutinaUiState())
    val estado: StateFlow<RutinaUiState> = _estado.asStateFlow()

    fun cargar() {
        _estado.update { it.copy(cargando = it.rutina == null, mensajeError = null) }
        viewModelScope.launch {
            when (val resultado = rutinaRepository.activa()) {
                is Resultado.Exito -> {
                    _estado.update {
                        val dias = resultado.datos.dias.map { d -> d.numero }
                        it.copy(
                            cargando = false,
                            rutina = resultado.datos,
                            sinRutina = false,
                            diaSeleccionado = if (it.diaSeleccionado in dias) it.diaSeleccionado else dias.firstOrNull() ?: 1,
                            diaDeHoy = TextosAgente.diaDeHoy(dias, LocalDate.now())
                        )
                    }
                    cargarSesionDeHoy(resultado.datos)
                }

                is Resultado.Error -> _estado.update {
                    if (resultado.codigo == 404) {
                        it.copy(cargando = false, rutina = null, sinRutina = true)
                    } else {
                        it.copy(cargando = false, mensajeError = resultado.mensaje)
                    }
                }
            }
        }
    }

    /** Marca como completada la sesion del dia de hoy. Una sesion no puede marcarse dos veces el mismo dia. */
    fun marcarSesionHoy() {
        val rutina = _estado.value.rutina ?: return
        val dia = _estado.value.diaDeHoy ?: return
        if (_estado.value.sesionHoyCompletada || _estado.value.marcandoSesion) return
        _estado.update { it.copy(marcandoSesion = true, mensajeError = null) }
        viewModelScope.launch {
            when (val resultado = agentesRepository.marcarSesion(rutina.id, dia)) {
                is Resultado.Exito -> _estado.update { it.copy(marcandoSesion = false, sesionHoyCompletada = true) }
                is Resultado.Error -> {
                    val yaMarcada = resultado.codigo == 409
                    _estado.update {
                        it.copy(
                            marcandoSesion = false,
                            sesionHoyCompletada = it.sesionHoyCompletada || yaMarcada,
                            mensajeError = if (yaMarcada) "Ya marcaste esta sesión como completada hoy." else resultado.mensaje
                        )
                    }
                }
            }
        }
    }

    private suspend fun cargarSesionDeHoy(rutina: RutinaDto) {
        val hoy = LocalDate.now()
        val diaHoy = _estado.value.diaDeHoy ?: return
        val completada = (agentesRepository.historialSesiones() as? Resultado.Exito<List<SesionDto>>)
            ?.datos
            ?.any { it.rutinaId == rutina.id && it.diaRutina == diaHoy && it.fecha == hoy.toString() }
            ?: false
        _estado.update { it.copy(sesionHoyCompletada = completada) }
    }

    fun seleccionarDia(numero: Int) {
        _estado.update { it.copy(diaSeleccionado = numero) }
    }

    fun mensajeMostrado() {
        _estado.update { it.copy(mensajeError = null) }
    }
}
