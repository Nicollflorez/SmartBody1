package com.smartbody.progreso.repository;

import com.smartbody.progreso.entity.AgenteMensaje;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AgenteMensajeRepository extends JpaRepository<AgenteMensaje, Long> {

    boolean existsByMensajeIdAndDireccion(String mensajeId, String direccion);
}
