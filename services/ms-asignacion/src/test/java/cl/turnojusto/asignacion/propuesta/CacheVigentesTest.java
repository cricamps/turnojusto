package cl.turnojusto.asignacion.propuesta;

import static org.assertj.core.api.Assertions.assertThat;

import cl.turnojusto.asignacion.propuesta.PropuestaDtos.PropuestaResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** O-9 (S8) · D-17: caché de la propuesta vigente por equipo y mes. */
class CacheVigentesTest {

    private static final class RelojMovil extends Clock {
        private Instant ahora = Instant.parse("2026-12-09T22:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return ahora;
        }

        void avanzar(Duration d) {
            ahora = ahora.plus(d);
        }
    }

    private final RelojMovil reloj = new RelojMovil();
    private final CacheVigentes cache = new CacheVigentes(reloj);
    private final AtomicInteger cargas = new AtomicInteger();

    private List<PropuestaResponse> cargar() {
        cargas.incrementAndGet();
        return List.of();
    }

    @Test
    @DisplayName("O-9: la segunda lectura del mismo equipo y mes no vuelve a Oracle")
    void reutilizaLaRespuesta() {
        cache.candidatas(1L, 2001L, 2026, 12, this::cargar);
        cache.candidatas(1L, 2001L, 2026, 12, this::cargar);

        assertThat(cargas).hasValue(1);
    }

    @Test
    @DisplayName("O-9: cada empresa, equipo y mes tiene su propia entrada")
    void separaPorEquipoYMes() {
        cache.candidatas(1L, 2001L, 2026, 12, this::cargar);
        cache.candidatas(1L, 2001L, 2027, 1, this::cargar);
        cache.candidatas(1L, 2002L, 2026, 12, this::cargar);
        cache.candidatas(2L, 2001L, 2026, 12, this::cargar);

        assertThat(cargas).hasValue(4);
        assertThat(cache.tamano()).isEqualTo(4);
    }

    @Test
    @DisplayName("O-9: vence a los 5 minutos")
    void vence() {
        cache.candidatas(1L, 2001L, 2026, 12, this::cargar);
        reloj.avanzar(CacheVigentes.VIGENCIA.plusSeconds(1));
        cache.candidatas(1L, 2001L, 2026, 12, this::cargar);

        assertThat(cargas).hasValue(2);
    }

    @Test
    @DisplayName("O-9: generar, editar, publicar o descartar descarta toda la caché")
    void seInvalida() {
        cache.candidatas(1L, 2001L, 2026, 12, this::cargar);
        cache.invalidar();
        cache.candidatas(1L, 2001L, 2026, 12, this::cargar);

        assertThat(cargas).hasValue(2);
    }
}
