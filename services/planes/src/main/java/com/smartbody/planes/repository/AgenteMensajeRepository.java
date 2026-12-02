package com.smartbody.planes.repository;

import com.smartbody.planes.entity.AgenteMensaje;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AgenteMensajeRepository extends JpaRepository<AgenteMensaje, Long> {

    boolean existsByMensajeIdAndDireccion(String mensajeId, String direccion);
}
