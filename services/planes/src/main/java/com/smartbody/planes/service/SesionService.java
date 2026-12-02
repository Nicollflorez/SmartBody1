package com.smartbody.planes.service;

import com.smartbody.comun.error.ApiException;
import com.smartbody.planes.dto.SesionResponse;
import com.smartbody.planes.entity.Rutina;
import com.smartbody.planes.entity.SesionCompletada;
import com.smartbody.planes.repository.RutinaRepository;
import com.smartbody.planes.repository.SesionCompletadaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Adherencia medida: el usuario marca como completada una sesion de su rutina activa, solo la del dia actual.
 * Una sesion no puede marcarse dos veces el mismo dia.
 */
@Service
public class SesionService {

    private static final int DIAS_HISTORIAL = 30;

    private final RutinaRepository rutinas;
    private final SesionCompletadaRepository sesiones;

    public SesionService(RutinaRepository rutinas, SesionCompletadaRepository sesiones) {
        this.rutinas = rutinas;
        this.sesiones = sesiones;
    }

    @Transactional
    public SesionResponse registrar(Long usuarioId, Long rutinaId, int diaRutina) {
        Rutina rutina = rutinas.findByIdAndUsuarioId(rutinaId, usuarioId)
                .orElseThrow(() -> ApiException.noEncontrado("No se encontró la rutina solicitada."));
        boolean existeElDia = rutina.getEjercicios().stream().anyMatch(e -> e.getDiaNumero() == diaRutina);
        if (!existeElDia) {
            throw ApiException.solicitudInvalida("El día " + diaRutina + " no pertenece a esta rutina.");
        }
        LocalDate hoy = LocalDate.now();
        if (sesiones.existsByUsuarioIdAndRutinaIdAndDiaRutinaAndFecha(usuarioId, rutinaId, diaRutina, hoy)) {
            throw ApiException.conflicto("Ya marcaste esta sesión como completada hoy.");
        }
        return SesionResponse.desde(sesiones.save(new SesionCompletada(usuarioId, rutinaId, diaRutina, hoy)));
    }

    @Transactional(readOnly = true)
    public List<SesionResponse> historial(Long usuarioId) {
        return sesiones.findByUsuarioIdAndFechaGreaterThanEqualOrderByFechaDescCreadoEnDesc(usuarioId,
                        LocalDate.now().minusDays(DIAS_HISTORIAL)).stream()
                .map(SesionResponse::desde)
                .toList();
    }
}
