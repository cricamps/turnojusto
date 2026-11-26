package cl.turnojusto.turnos.configuracion;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Acceso a TUR.CONFIG_TURNO; siempre filtrado por empresa. */
public interface ConfigTurnoRepository extends JpaRepository<ConfigTurno, Long> {

    List<ConfigTurno> findByEmpresaIdAndEquipoIdOrderByDiaSemanaAscHoraInicioAsc(Long empresaId, Long equipoId);

    List<ConfigTurno> findByEmpresaIdAndSucursalIdOrderByEquipoIdAscDiaSemanaAscHoraInicioAsc(Long empresaId,
                                                                                               Long sucursalId);

    List<ConfigTurno> findByEmpresaIdOrderByEquipoIdAscDiaSemanaAscHoraInicioAsc(Long empresaId);

    List<ConfigTurno> findByEquipoIdAndDiaSemanaAndHoraInicioAndActivoTrue(Long equipoId, Integer diaSemana,
                                                                         String horaInicio);

    Optional<ConfigTurno> findByIdAndEmpresaId(Long id, Long empresaId);
}
