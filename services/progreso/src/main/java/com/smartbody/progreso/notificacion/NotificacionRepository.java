package com.smartbody.progreso.notificacion;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Todas las consultas filtran por usuario: nadie ve ni marca avisos ajenos. */
public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {

    List<Notificacion> findTop50ByUsuarioIdOrderByCreadaEnDesc(Long usuarioId);

    List<Notificacion> findByUsuarioIdAndEntregadaFalseOrderByCreadaEnAsc(Long usuarioId);

    Optional<Notificacion> findByIdAndUsuarioId(Long id, Long usuarioId);

    boolean existsByUsuarioIdAndTipoAndCreadaEnAfter(Long usuarioId, String tipo, LocalDateTime desde);

    List<Notificacion> findByUsuarioIdAndLeidaFalse(Long usuarioId);
}
