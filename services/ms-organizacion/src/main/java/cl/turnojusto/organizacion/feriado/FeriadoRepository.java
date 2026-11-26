package cl.turnojusto.organizacion.feriado;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso a ORG.FERIADO. Los días especiales siempre se filtran por empresa. */
public interface FeriadoRepository extends JpaRepository<Feriado, Long> {

    /** Feriados nacionales y regionales; con región nula se devuelven todos los regionales. */
    @Query("""
            select f from Feriado f
             where f.fecha between :desde and :hasta
               and (f.alcance = 'NACIONAL'
                    or (f.alcance = 'REGIONAL' and (:region is null or f.regionCodigo = :region)))
             order by f.fecha""")
    List<Feriado> comunes(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta,
                          @Param("region") String region);

    @Query("""
            select f from Feriado f
             where f.alcance = 'SUCURSAL' and f.empresaId = :empresaId
               and (:sucursalId is null or f.sucursalId = :sucursalId)
               and f.fecha between :desde and :hasta
             order by f.fecha""")
    List<Feriado> especiales(@Param("empresaId") Long empresaId, @Param("sucursalId") Long sucursalId,
                             @Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    Optional<Feriado> findByIdAndEmpresaId(Long id, Long empresaId);

    boolean existsByAlcanceAndSucursalIdAndFecha(String alcance, Long sucursalId, LocalDate fecha);
}
