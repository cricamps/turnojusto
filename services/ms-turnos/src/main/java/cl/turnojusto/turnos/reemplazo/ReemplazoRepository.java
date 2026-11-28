package cl.turnojusto.turnos.reemplazo;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Acceso a TUR.REEMPLAZO. */
public interface ReemplazoRepository extends JpaRepository<Reemplazo, Long> {

    /** Últimas solicitudes de la empresa (la bandeja y el historial se filtran por rol en el servicio). */
    List<Reemplazo> findTop300ByEmpresaIdOrderByIdDesc(Long empresaId);

    /** Solicitudes abiertas de un turno: solo puede haber una a la vez. */
    boolean existsByAsignacionTurnoIdAndEstadoIn(Long asignacionTurnoId, Collection<String> estados);

    /** Solicitudes abiertas de todas las empresas, para el proceso de vencimiento. */
    List<Reemplazo> findByEstadoIn(Collection<String> estados);

    /** Reemplazos de un conjunto de turnos (reportes). */
    List<Reemplazo> findByEmpresaIdAndAsignacionTurnoIdIn(Long empresaId, Collection<Long> asignaciones);
}
