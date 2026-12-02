package com.smartbody.planes.repository;

import com.smartbody.planes.entity.SesionCompletada;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface SesionCompletadaRepository extends JpaRepository<SesionCompletada, Long> {

    boolean existsByUsuarioIdAndRutinaIdAndDiaRutinaAndFecha(Long usuarioId, Long rutinaId, int diaRutina, LocalDate fecha);

    boolean existsByUsuarioId(Long usuarioId);

    long countByUsuarioIdAndFechaBetween(Long usuarioId, LocalDate desde, LocalDate hasta);

    List<SesionCompletada> findByUsuarioIdAndFechaGreaterThanEqualOrderByFechaDescCreadoEnDesc(Long usuarioId, LocalDate desde);
}
