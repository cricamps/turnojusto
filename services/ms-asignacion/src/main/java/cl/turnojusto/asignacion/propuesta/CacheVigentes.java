package cl.turnojusto.asignacion.propuesta;

import cl.turnojusto.asignacion.propuesta.PropuestaDtos.PropuestaResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Caché de lectura de la propuesta vigente de cada equipo y mes (optimización O-9 del Sprint 4, defecto D-17).
 *
 * <p>Abrir la pantalla de generación pide la propuesta del mes, y armarla cuesta cuatro viajes de AWS
 * (Virginia) a Oracle Cloud (Santiago): la propuesta, sus cuotas, sus turnos y sus excepciones. En la carga
 * de 50 usuarios fue la consulta más lenta (p95 1.002 ms). Solo ms-asignacion escribe propuestas y en QA
 * corre un único contenedor, así que la respuesta se guarda en memoria 5 minutos y se descarta entera cada
 * vez que una propuesta se genera, edita, publica o descarta.</p>
 *
 * <p>Se guardan todas las candidatas (generadas, ajustadas y publicadas) con su sucursal; la visibilidad
 * del usuario se aplica después, igual que sin caché.</p>
 */
public class CacheVigentes {

    static final Duration VIGENCIA = Duration.ofMinutes(5);

    private final Clock reloj;
    private final Map<String, Entrada> porMes = new ConcurrentHashMap<>();

    public CacheVigentes(Clock reloj) {
        this.reloj = reloj;
    }

    /** Candidatas del equipo y mes; las carga con {@code cargar} si no están o vencieron. */
    public List<PropuestaResponse> candidatas(Long empresaId, Long equipoId, int anio, int mes,
                                              Supplier<List<PropuestaResponse>> cargar) {
        String clave = empresaId + ":" + equipoId + ":" + anio + ":" + mes;
        Instant ahora = reloj.instant();
        Entrada e = porMes.get(clave);
        if (e != null && e.vence().isAfter(ahora)) {
            return e.propuestas();
        }
        List<PropuestaResponse> propuestas = List.copyOf(cargar.get());
        porMes.put(clave, new Entrada(propuestas, ahora.plus(VIGENCIA)));
        return propuestas;
    }

    /**
     * Se llama en cada escritura de propuestas. Limpia ahora y otra vez al confirmar la transacción, para
     * que una lectura concurrente no deje en caché el estado anterior.
     */
    public void invalidar() {
        porMes.clear();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    porMes.clear();
                }
            });
        }
    }

    int tamano() {
        return porMes.size();
    }

    private record Entrada(List<PropuestaResponse> propuestas, Instant vence) {
    }
}
