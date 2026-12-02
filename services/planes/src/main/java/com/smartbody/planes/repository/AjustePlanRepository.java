package com.smartbody.planes.repository;

import com.smartbody.planes.entity.AjustePlan;
import com.smartbody.planes.entity.EstadoAjuste;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Las consultas de ajustes filtran por usuario: un usuario nunca ve ni resuelve ajustes ajenos (RNF06). */
public interface AjustePlanRepository extends JpaRepository<AjustePlan, Long> {

    List<AjustePlan> findByUsuarioIdAndEstadoOrderByCreadoEnDesc(Long usuarioId, EstadoAjuste estado);

    Optional<AjustePlan> findByIdAndUsuarioId(Long id, Long usuarioId);

    boolean existsByUsuarioIdAndCreadoEnAfter(Long usuarioId, LocalDateTime limite);

    List<AjustePlan> findByEstadoAndCreadoEnBefore(EstadoAjuste estado, LocalDateTime limite);

    List<AjustePlan> findByAccionAndEstado(String accion, EstadoAjuste estado);
}
