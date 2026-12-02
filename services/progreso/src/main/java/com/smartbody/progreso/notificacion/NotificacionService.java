package com.smartbody.progreso.notificacion;

import com.smartbody.comun.error.ApiException;
import com.smartbody.progreso.entity.Prediccion;
import com.smartbody.progreso.repository.PrediccionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/** Crea los avisos de peso y los entrega a la app. */
@Service
public class NotificacionService {

    private final NotificacionRepository notificaciones;
    private final PrediccionRepository predicciones;

    public NotificacionService(NotificacionRepository notificaciones, PrediccionRepository predicciones) {
        this.notificaciones = notificaciones;
        this.predicciones = predicciones;
    }

    /** Avisos que corresponden a una medida nueva frente a la anterior. */
    @Transactional
    public void avisarPorPeso(Long usuarioId, Double pesoAnterior, double pesoNuevo) {
        Optional<Prediccion> estimacion = predicciones.findByUsuarioIdOrderByFechaPrediccionDesc(usuarioId)
                .stream().findFirst();
        String objetivo = estimacion.map(Prediccion::getObjetivo).orElse(null);
        Double pesoObjetivo = estimacion.map(Prediccion::getPesoObjetivoKg).orElse(null);
        boolean objetivoYaAvisado = estimacion.map(p ->
                notificaciones.existsByUsuarioIdAndTipoAndCreadaEnAfter(usuarioId,
                        ReglasNotificacionPeso.TIPO_OBJETIVO, p.getFechaPrediccion())).orElse(false);

        for (ReglasNotificacionPeso.Aviso aviso : ReglasNotificacionPeso.avisosDePeso(objetivo, pesoAnterior,
                pesoNuevo, pesoObjetivo, objetivoYaAvisado)) {
            notificaciones.save(new Notificacion(usuarioId, aviso.tipo(), aviso.titulo(), aviso.mensaje()));
        }
    }

    @Transactional(readOnly = true)
    public List<Notificacion> recientes(Long usuarioId) {
        return notificaciones.findTop50ByUsuarioIdOrderByCreadaEnDesc(usuarioId);
    }

    /** Avisos que la app aun no ha mostrado en el celular. Al devolverlos quedan entregados. */
    @Transactional
    public List<Notificacion> pendientesDeEntregar(Long usuarioId) {
        List<Notificacion> pendientes = notificaciones.findByUsuarioIdAndEntregadaFalseOrderByCreadaEnAsc(usuarioId);
        pendientes.forEach(Notificacion::marcarEntregada);
        return pendientes;
    }

    @Transactional
    public Notificacion marcarLeida(Long usuarioId, Long id) {
        Notificacion aviso = notificaciones.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> ApiException.noEncontrado("No existe ese aviso."));
        aviso.marcarLeida();
        return aviso;
    }

    @Transactional
    public int marcarTodasLeidas(Long usuarioId) {
        List<Notificacion> sinLeer = notificaciones.findByUsuarioIdAndLeidaFalse(usuarioId);
        sinLeer.forEach(Notificacion::marcarLeida);
        return sinLeer.size();
    }
}
