package cl.turnojusto.turnos.calendario;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso a TUR.CALENDARIO; siempre filtrado por empresa. */
public interface CalendarioRepository extends JpaRepository<Calendario, Long> {

    Optional<Calendario> findByIdAndEmpresaId(Long id, Long empresaId);

    Optional<Calendario> findByEmpresaIdAndEquipoIdAndAnioAndMesAndEstado(Long empresaId, Long equipoId, Integer anio,
                                                                          Integer mes, String estado);

    @Query("select coalesce(max(c.numeroVersion), 0) from Calendario c where c.equipoId = :equipoId and c.anio = :anio and c.mes = :mes")
    int ultimaVersion(@Param("equipoId") Long equipoId, @Param("anio") int anio, @Param("mes") int mes);

    List<Calendario> findByEmpresaIdAndEquipoIdAndAnioAndMesOrderByNumeroVersionDesc(Long empresaId, Long equipoId,
                                                                                     Integer anio, Integer mes);
}
