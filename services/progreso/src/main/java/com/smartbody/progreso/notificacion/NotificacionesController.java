package com.smartbody.progreso.notificacion;

import com.smartbody.comun.seguridad.UsuarioAutenticado;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Avisos para el usuario: lista, entrega al celular y marcado como leidos. */
@RestController
@RequestMapping("/api/notificaciones")
public class NotificacionesController {

    public record NotificacionResponse(Long id, String tipo, String titulo, String mensaje, LocalDateTime creadaEn,
                                       boolean leida) {

        static NotificacionResponse desde(Notificacion n) {
            return new NotificacionResponse(n.getId(), n.getTipo(), n.getTitulo(), n.getMensaje(), n.getCreadaEn(),
                    n.isLeida());
        }
    }

    private final NotificacionService servicio;

    public NotificacionesController(NotificacionService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<NotificacionResponse> recientes(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        return servicio.recientes(usuario.id()).stream().map(NotificacionResponse::desde).toList();
    }

    /** Lo usa la app en segundo plano para mostrar en el celular los avisos nuevos (solo una vez cada uno). */
    @GetMapping("/pendientes-dispositivo")
    public List<NotificacionResponse> pendientesDispositivo(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        return servicio.pendientesDeEntregar(usuario.id()).stream().map(NotificacionResponse::desde).toList();
    }

    @PostMapping("/{id}/leida")
    public NotificacionResponse marcarLeida(@AuthenticationPrincipal UsuarioAutenticado usuario,
                                            @PathVariable Long id) {
        return NotificacionResponse.desde(servicio.marcarLeida(usuario.id(), id));
    }

    @PostMapping("/leer-todas")
    public Map<String, Integer> leerTodas(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        return Map.of("marcadas", servicio.marcarTodasLeidas(usuario.id()));
    }
}
