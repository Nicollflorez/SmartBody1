package com.smartbody.planes.service;

import com.smartbody.comun.error.ApiException;
import com.smartbody.planes.agente.AccionAjuste;
import com.smartbody.planes.agente.ReglasAjuste;
import com.smartbody.planes.entity.Ejercicio;
import com.smartbody.planes.entity.Rutina;
import com.smartbody.planes.entity.RutinaEjercicio;
import com.smartbody.planes.entity.TipoEjercicio;
import com.smartbody.planes.repository.EjercicioRepository;
import com.smartbody.planes.repository.RutinaRepository;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Crea una nueva version de la rutina activa para un ajuste. La version anterior no se edita: queda
 * inactiva en el historial (y puede reactivarse al terminar una semana de descarga).
 */
@Component
public class VersionadorRutina {

    private static final int DURACION_CARDIO_SEG = 25 * 60;
    private static final int DESCANSO_CARDIO_SEG = 60;

    private final RutinaRepository rutinas;
    private final EjercicioRepository ejercicios;

    public VersionadorRutina(RutinaRepository rutinas, EjercicioRepository ejercicios) {
        this.rutinas = rutinas;
        this.ejercicios = ejercicios;
    }

    public Rutina crearVersion(Long usuarioId, Rutina actual, AccionAjuste accion, Set<Long> restriccionIds) {
        Rutina nueva = new Rutina();
        nueva.setUsuarioId(usuarioId);
        nueva.setObjetivo(actual.getObjetivo());
        nueva.setNombre(actual.getNombre());
        nueva.setDiasPorSemana(actual.getDiasPorSemana());
        nueva.setMinutosPorSesion(actual.getMinutosPorSesion());
        for (RutinaEjercicio item : actual.getEjercicios()) {
            nueva.agregarEjercicio(copiar(item, accion));
        }
        if (accion == AccionAjuste.AGREGAR_CARDIO) {
            nueva.agregarEjercicio(sesionCardio(actual.getDiasPorSemana() + 1, cardioCompatible(restriccionIds)));
            nueva.setDiasPorSemana(actual.getDiasPorSemana() + 1);
        }
        rutinas.desactivarRutinasActivas(usuarioId);
        return rutinas.save(nueva);
    }

    /** Aumenta o reduce el volumen de un ejercicio; las series no cambian salvo en la semana de descarga. */
    static RutinaEjercicio copiar(RutinaEjercicio item, AccionAjuste accion) {
        int series = item.getSeries();
        Integer repeticiones = item.getRepeticiones();
        Integer duracion = item.getDuracionSeg();
        double factor = switch (accion) {
            case AUMENTAR_VOLUMEN -> 1 + ReglasAjuste.FACTOR_VOLUMEN;
            case SEMANA_DESCARGA -> 1 - ReglasAjuste.FACTOR_DESCARGA;
            default -> 1.0;
        };
        if (factor != 1.0) {
            repeticiones = repeticiones == null ? null : (int) Math.round(repeticiones * factor);
            duracion = duracion == null ? null : (int) Math.round(duracion * factor);
            if (accion == AccionAjuste.SEMANA_DESCARGA) {
                series = Math.max(1, (int) Math.round(series * factor));
            }
        }
        RutinaEjercicio copia = new RutinaEjercicio();
        copia.setEjercicio(item.getEjercicio());
        copia.setDiaNumero(item.getDiaNumero());
        copia.setOrden(item.getOrden());
        copia.setSeries(series);
        copia.setRepeticiones(repeticiones);
        copia.setDuracionSeg(duracion);
        copia.setDescansoSeg(item.getDescansoSeg());
        return copia;
    }

    private Ejercicio cardioCompatible(Set<Long> restriccionIds) {
        return ejercicios.findAllConContraindicaciones().stream()
                .filter(e -> e.getTipo() == TipoEjercicio.CARDIO && !e.estaContraindicadoPara(restriccionIds))
                .findFirst()
                .orElseThrow(() -> ApiException.conflicto("No hay un ejercicio de cardio compatible con tu perfil."));
    }

    private static RutinaEjercicio sesionCardio(int dia, Ejercicio cardio) {
        RutinaEjercicio sesion = new RutinaEjercicio();
        sesion.setEjercicio(cardio);
        sesion.setDiaNumero(dia);
        sesion.setOrden(1);
        sesion.setSeries(1);
        sesion.setRepeticiones(null);
        sesion.setDuracionSeg(DURACION_CARDIO_SEG);
        sesion.setDescansoSeg(DESCANSO_CARDIO_SEG);
        return sesion;
    }
}
