package cl.turnojusto.empleados.disponibilidad;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso a EMP.DISPONIBILIDAD; siempre filtrado por empresa. */
public interface DisponibilidadRepository extends JpaRepository<Disponibilidad, Long> {

    List<Disponibilidad> findByEmpresaIdAndEmpleadoIdOrderByFechaDesdeDesc(Long empresaId, Long empleadoId);

    Optional<Disponibilidad> findByIdAndEmpresaIdAndEmpleadoId(Long id, Long empresaId, Long empleadoId);

    @Query("""
            select count(d) > 0 from Disponibilidad d
             where d.empleadoId = :empleadoId and d.fechaDesde <= :hasta and d.fechaHasta >= :desde""")
    boolean existeCruce(@Param("empleadoId") Long empleadoId, @Param("desde") LocalDate desde,
                        @Param("hasta") LocalDate hasta);

    /**
     * Personas de la empresa con alguna restricción (cualquier tipo) que cubre la fecha. Lo usa ms-turnos
     * para no aceptar como reemplazante a quien no puede ese día (CP-30).
     */
    @Query("""
            select distinct d.empleadoId from Disponibilidad d
             where d.empresaId = :empresaId and d.fechaDesde <= :fecha and d.fechaHasta >= :fecha
             order by d.empleadoId""")
    List<Long> noDisponiblesEl(@Param("empresaId") Long empresaId, @Param("fecha") LocalDate fecha);

    /** Restricciones de los integrantes actuales de un equipo que se cruzan con el rango. */
    @Query("""
            select d from Disponibilidad d, Empleado e
             where e.id = d.empleadoId and e.empresaId = :empresaId and e.equipoId = :equipoId
               and (:sucursalId is null or e.sucursalId = :sucursalId)
               and d.fechaDesde <= :hasta and d.fechaHasta >= :desde
             order by d.empleadoId, d.fechaDesde""")
    List<Disponibilidad> delEquipo(@Param("empresaId") Long empresaId, @Param("equipoId") Long equipoId,
                                   @Param("sucursalId") Long sucursalId, @Param("desde") LocalDate desde,
                                   @Param("hasta") LocalDate hasta);
}
