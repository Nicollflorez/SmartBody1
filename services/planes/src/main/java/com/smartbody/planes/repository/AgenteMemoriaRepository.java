package com.smartbody.planes.repository;

import com.smartbody.planes.entity.AgenteMemoria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AgenteMemoriaRepository extends JpaRepository<AgenteMemoria, Long> {

    Optional<AgenteMemoria> findFirstByAgenteAndReferencia(String agente, String referencia);

    /** Promedio y numero de recompensas que el usuario ha dado a esta accion. */
    @Query("select avg(m.recompensa), count(m) from AgenteMemoria m where m.usuarioId = :usuarioId "
            + "and m.agente = 'PLANES' and m.accion = :accion and m.recompensa is not null")
    List<Object[]> promedioDelUsuario(@Param("usuarioId") Long usuarioId, @Param("accion") String accion);

    /** Promedio de todos los usuarios con el mismo objetivo (arranque en frio). */
    @Query("select avg(m.recompensa), count(m) from AgenteMemoria m where m.objetivo = :objetivo "
            + "and m.agente = 'PLANES' and m.accion = :accion and m.recompensa is not null")
    List<Object[]> promedioDelObjetivo(@Param("objetivo") String objetivo, @Param("accion") String accion);

    @Query("select avg(m.recompensa) from AgenteMemoria m where m.agente = 'PLANES' and m.accion = :accion "
            + "and m.recompensa is not null")
    Double promedioGlobal(@Param("accion") String accion);
}
