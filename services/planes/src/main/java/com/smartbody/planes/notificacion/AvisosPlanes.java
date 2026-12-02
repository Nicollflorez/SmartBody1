package com.smartbody.planes.notificacion;

import com.smartbody.planes.repository.NotificacionRepository;
import org.springframework.stereotype.Component;

/**
 * Crea avisos para el usuario desde planes: ajustes sugeridos o aplicados, rutina nueva y plan nuevo.
 * Un fallo al crear el aviso nunca interrumpe la operacion principal (el aviso es secundario).
 */
@Component
public class AvisosPlanes {

    private final NotificacionRepository notificaciones;

    public AvisosPlanes(NotificacionRepository notificaciones) {
        this.notificaciones = notificaciones;
    }

    public void avisar(Long usuarioId, String tipo, String titulo, String mensaje) {
        try {
            notificaciones.save(new Notificacion(usuarioId, tipo, titulo, mensaje));
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(AvisosPlanes.class)
                    .warn("No se pudo guardar el aviso {} del usuario {}: {}", tipo, usuarioId, e.getMessage());
        }
    }
}
