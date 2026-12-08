package cl.turnojusto.turnos.configuracion;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Caché de lectura de la configuración de turnos por equipo (optimización del Sprint 4, O-4).
 *
 * <p>Mis turnos y el calendario publicado leen la configuración de turnos del equipo en cada
 * consulta, y la base de datos está en Oracle Cloud (Santiago) mientras los microservicios corren
 * en AWS (Virginia): cada consulta cuesta un viaje de ida y vuelta entre nubes. La configuración
 * cambia pocas veces al mes, así que se guarda en memoria por equipo durante 5 minutos y se
 * descarta completa cada vez que ms-turnos crea, edita, activa o desactiva un turno.</p>
 *
 * <p>Las entidades guardadas se usan solo para leer nombre y horario; nunca se modifican.</p>
 */
@Component
public class CatalogoTurnos {

    static final Duration VIGENCIA = Duration.ofMinutes(5);

    private final ConfigTurnoRepository configuraciones;
    private final Clock reloj;
    private final Map<String, Entrada> porEquipo = new ConcurrentHashMap<>();

    @Autowired
    public CatalogoTurnos(ConfigTurnoRepository configuraciones, Optional<Clock> reloj) {
        this.configuraciones = configuraciones;
        this.reloj = reloj.orElse(Clock.systemUTC());
    }

    /** Turnos configurados del equipo, desde la caché si está vigente. */
    public List<ConfigTurno> delEquipo(Long empresaId, Long equipoId) {
        String clave = empresaId + ":" + equipoId;
        Instant ahora = reloj.instant();
        Entrada e = porEquipo.get(clave);
        if (e != null && e.vence().isAfter(ahora)) {
            return e.turnos();
        }
        List<ConfigTurno> turnos = List.copyOf(
                configuraciones.findByEmpresaIdAndEquipoIdOrderByDiaSemanaAscHoraInicioAsc(empresaId, equipoId));
        porEquipo.put(clave, new Entrada(turnos, ahora.plus(VIGENCIA)));
        return turnos;
    }

    /** Turnos de varios equipos indexados por id (Mis turnos puede mezclar equipos tras un traslado). */
    public Map<Long, ConfigTurno> porId(Long empresaId, Collection<Long> equipos) {
        Map<Long, ConfigTurno> mapa = new HashMap<>();
        for (Long equipo : equipos) {
            for (ConfigTurno t : delEquipo(empresaId, equipo)) {
                mapa.put(t.getId(), t);
            }
        }
        return mapa;
    }

    /**
     * Se llama después de cualquier cambio en la configuración de turnos. Limpia ahora y otra vez al
     * confirmar la transacción, para que una consulta concurrente no deje en caché la versión anterior.
     */
    public void invalidar() {
        porEquipo.clear();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    porEquipo.clear();
                }
            });
        }
    }

    private record Entrada(List<ConfigTurno> turnos, Instant vence) {
    }
}
