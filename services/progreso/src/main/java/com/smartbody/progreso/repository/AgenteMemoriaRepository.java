package com.smartbody.progreso.repository;

import com.smartbody.progreso.entity.AgenteMemoria;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AgenteMemoriaRepository extends JpaRepository<AgenteMemoria, Long> {

    Optional<AgenteMemoria> findFirstByUsuarioIdAndAgenteAndAccionOrderByCreadoEnDesc(Long usuarioId, String agente,
                                                                                      String accion);

    Optional<AgenteMemoria> findFirstByUsuarioIdAndAgenteAndAccionAndReferencia(Long usuarioId, String agente,
                                                                                String accion, String referencia);

    List<AgenteMemoria> findByAgenteAndAccionAndRecompensaIsNullAndCreadoEnBefore(String agente, String accion,
                                                                                  LocalDateTime limite);
}
