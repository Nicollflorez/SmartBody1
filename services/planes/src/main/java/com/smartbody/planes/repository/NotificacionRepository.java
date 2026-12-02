package com.smartbody.planes.repository;

import com.smartbody.planes.notificacion.Notificacion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {
}
