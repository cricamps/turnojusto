package cl.turnojusto.asignacion.propuesta;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso a ASG.PROPUESTA; siempre filtrado por empresa. */
public interface PropuestaRepository extends JpaRepository<Propuesta, Long> {

    Optional<Propuesta> findByIdAndEmpresaId(Long id, Long empresaId);

    List<Propuesta> findByEmpresaIdAndEquipoIdAndAnioAndMesAndEstadoIn(Long empresaId, Long equipoId, Integer anio,
                                                                        Integer mes, Collection<String> estados);

    /** Última propuesta publicada de un mes anterior: de ahí sale el déficit previo de cada persona. */
    @Query("""
            select p from Propuesta p
             where p.empresaId = :empresaId and p.equipoId = :equipoId and p.estado = 'PUBLICADA'
               and (p.anio * 100 + p.mes) < :periodo
             order by p.anio desc, p.mes desc, p.publicadaEn desc""")
    List<Propuesta> publicadasAnteriores(@Param("empresaId") Long empresaId, @Param("equipoId") Long equipoId,
                                         @Param("periodo") int periodo);
}
