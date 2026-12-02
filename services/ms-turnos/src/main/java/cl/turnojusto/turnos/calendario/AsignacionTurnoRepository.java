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

    /** Turnos de calendarios publicados de la empresa en un rango (reportes de equidad, F11). */
    @Query("""
            select a from AsignacionTurno a join fetch a.calendario c
             where c.empresaId = :empresaId and c.estado = 'PUBLICADO'
               and a.fecha between :desde and :hasta
             order by a.fecha""")
    List<AsignacionTurno> publicadasEntre(@Param("empresaId") Long empresaId, @Param("desde") LocalDate desde,
                                          @Param("hasta") LocalDate hasta);

    /** Turnos publicados que se cubrieron con un reemplazo aprobado en un rango. */
    @Query("""
            select a from AsignacionTurno a join a.calendario c
             where c.empresaId = :empresaId and c.estado = 'PUBLICADO' and a.empleadoEfectivoId is not null
               and a.fecha between :desde and :hasta""")
    List<AsignacionTurno> reemplazadasEntre(@Param("empresaId") Long empresaId, @Param("desde") LocalDate desde,
                                            @Param("hasta") LocalDate hasta);

    /**
     * Turnos publicados que una persona tiene desde una fecha: los suyos como titular sin reemplazo
     * y los que cubre por un reemplazo aprobado (para liberarlos en un traslado o desactivación).
     */
    @Query("""
            select a from AsignacionTurno a join fetch a.calendario c
             where c.empresaId = :empresaId and c.estado = 'PUBLICADO' and a.fecha >= :desde
               and ((a.empleadoId = :empleadoId and a.estado = 'ASIGNADO')
                 or (a.empleadoEfectivoId = :empleadoId and a.estado = 'REEMPLAZADO'))
             order by a.fecha""")
    List<AsignacionTurno> futurosDe(@Param("empresaId") Long empresaId, @Param("empleadoId") Long empleadoId,
                                    @Param("desde") LocalDate desde);
}
