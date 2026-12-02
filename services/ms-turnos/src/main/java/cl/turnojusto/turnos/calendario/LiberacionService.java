package cl.turnojusto.turnos.calendario;

import cl.turnojusto.turnos.reemplazo.ReemplazoRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Libera los turnos futuros de una persona cuando ms-empleados publica que se trasladó o se
 * desactivó (CP-09 y CP-15). Es idempotente: un turno ya liberado no vuelve a cambiar, así que
 * procesar dos veces el mismo evento deja el mismo resultado.
 */
@Service
public class LiberacionService {

    private static final Logger LOG = LoggerFactory.getLogger(LiberacionService.class);

    private final AsignacionTurnoRepository asignaciones;
    private final HistorialCambioRepository historial;
    private final ReemplazoRepository reemplazos;
    private final JsonMapper json;

    public LiberacionService(AsignacionTurnoRepository asignaciones, HistorialCambioRepository historial,
                             ReemplazoRepository reemplazos, JsonMapper json) {
        this.asignaciones = asignaciones;
        this.historial = historial;
        this.reemplazos = reemplazos;
        this.json = json;
    }

    /**
     * @param equipoQueConserva en un traslado, el equipo de destino: sus turnos no se liberan
     *                          (null en una desactivación: se liberan todos)
     * @return cantidad de turnos liberados
     */
    @Transactional
    public int liberar(Long empresaId, Long empleadoId, LocalDate desde, Long equipoQueConserva, String motivo) {
        List<AsignacionTurno> futuros = asignaciones.futurosDe(empresaId, empleadoId, desde);
        int liberados = 0;
        for (AsignacionTurno a : futuros) {
            if (equipoQueConserva != null && Objects.equals(a.getCalendario().getEquipoId(), equipoQueConserva)) {
                continue;
            }
            Long cubria = a.cubiertoPor();
            if (!a.liberar()) {
                continue;
            }
            a.auditar("sistema");
            asignaciones.save(a);
            historial.save(new HistorialCambio(a.getCalendario(), a.getId(), "LIBERACION",
                    json.writeValueAsString(Map.of("empleadoId", cubria)),
                    json.writeValueAsString(Map.of("motivo", motivo)), "sistema"));
            reemplazos.findByEmpresaIdAndAsignacionTurnoIdIn(empresaId, List.of(a.getId())).stream()
                    .filter(r -> r.abierto()).forEach(r -> {
                        r.cancelar();
                        r.auditar("sistema");
                        reemplazos.save(r);
                    });
            liberados++;
        }
        LOG.info("{} turno(s) de la persona {} liberados desde {} ({})", liberados, empleadoId, desde, motivo);
        return liberados;
    }
}
