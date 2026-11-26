package cl.turnojusto.turnos.outbox;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Acceso a TUR.OUTBOX_EVENTO. */
public interface OutboxRepository extends JpaRepository<OutboxEvento, String> {

    List<OutboxEvento> findTop20ByEstadoOrderByCreadoEnAsc(String estado);
}
