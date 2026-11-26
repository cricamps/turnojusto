package cl.turnojusto.turnos.calendario;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso a TUR.ASIGNACION_TURNO. */
public interface AsignacionTurnoRepository extends JpaRepository<AsignacionTurno, Long> {

    boolean existsByConfigTurnoId(Long configTurnoId);

    /** Turnos publicados de una persona en un rango (Mis turnos). */
    @Query("""
            select a from AsignacionTurno a join fetch a.calendario c
             where c.empresaId = :empresaId and c.estado = 'PUBLICADO'
               and (a.empleadoId = :empleadoId or a.empleadoEfectivoId = :empleadoId)
               and a.fecha between :desde and :hasta
             order by a.fecha""")
    List<AsignacionTurno> publicadosDe(@Param("empresaId") Long empresaId, @Param("empleadoId") Long empleadoId,
                                       @Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);
}
