package cl.turnojusto.turnos.calendario;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Acceso a TUR.HISTORIAL_CAMBIO. */
public interface HistorialCambioRepository extends JpaRepository<HistorialCambio, Long> {

    List<HistorialCambio> findByCalendarioIdInOrderByRealizadoEnDescIdDesc(List<Long> calendarioIds);
}
