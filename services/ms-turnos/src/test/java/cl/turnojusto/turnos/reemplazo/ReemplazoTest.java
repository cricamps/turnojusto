package cl.turnojusto.turnos.reemplazo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cl.turnojusto.turnos.comun.ReglaNegocioException;
import cl.turnojusto.turnos.reemplazo.Reemplazo.Lado;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Máquina de estados de la doble aprobación (mismas reglas que CK_REEMPLAZO_3 a 8). */
class ReemplazoTest {

    private static final OffsetDateTime AHORA = OffsetDateTime.parse("2026-12-01T10:00:00-03:00");

    private static Reemplazo interno() {
        return new Reemplazo(1000L, 1001L, 7L, 3002L, 3003L, 1001L, "Control médico");
    }

    private static Reemplazo entreSucursales() {
        return new Reemplazo(1000L, 1001L, 7L, 3002L, 3010L, 1002L, "Viaje");
    }

    @Test
    @DisplayName("CP-08: un reemplazo interno queda APROBADO con la sola decisión de destino")
    void internoUnaAprobacion() {
        Reemplazo r = interno();
        assertThat(r.getTipo()).isEqualTo(Reemplazo.INTERNO);
        assertThat(r.pendiente(Lado.ORIGEN)).isFalse();
        assertThat(r.decidir(Lado.DESTINO, true, null, 3001L, "oid", AHORA)).isTrue();
        assertThat(r.getEstado()).isEqualTo(Reemplazo.APROBADO);
    }

    @Test
    @DisplayName("CP-33: entre sucursales, la primera aprobación deja APROBACION_PARCIAL y la segunda APROBADO")
    void entreSucursalesDobleAprobacion() {
        Reemplazo r = entreSucursales();
        assertThat(r.decidir(Lado.ORIGEN, true, null, 3020L, "oid-maipu", AHORA)).isFalse();
        assertThat(r.getEstado()).isEqualTo(Reemplazo.APROBACION_PARCIAL);
        assertThat(r.decidir(Lado.DESTINO, true, "Ok", 3001L, "oid-centro", AHORA)).isTrue();
        assertThat(r.getEstado()).isEqualTo(Reemplazo.APROBADO);
    }

    @Test
    @DisplayName("CP-33: si un coordinador rechaza, el estado es final y la otra decisión ya no se pide")
    void rechazoFinal() {
        Reemplazo r = entreSucursales();
        r.decidir(Lado.DESTINO, true, null, 3001L, "oid", AHORA);
        r.decidir(Lado.ORIGEN, false, "Falta personal en Maipú", 3020L, "oid2", AHORA);
        assertThat(r.getEstado()).isEqualTo(Reemplazo.RECHAZADO);
        assertThat(r.pendiente(Lado.ORIGEN)).isFalse();
        assertThatThrownBy(r::cancelar).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("CP-29: el rechazo exige motivo (regla del dominio)")
    void rechazoSinMotivo() {
        assertThatThrownBy(() -> interno().decidir(Lado.DESTINO, false, "  ", 3001L, "oid", AHORA))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("motivo");
    }

    @Test
    @DisplayName("CP-33 (CK_REEMPLAZO_7): ninguna decisión la toma el solicitante, el reemplazante ni el mismo coordinador dos veces")
    void separacionDeFunciones() {
        assertThatThrownBy(() -> interno().decidir(Lado.DESTINO, true, null, 3002L, "oid", AHORA))
                .isInstanceOf(ReglaNegocioException.class);
        Reemplazo r = entreSucursales();
        r.decidir(Lado.DESTINO, true, null, 3001L, "oid", AHORA);
        assertThatThrownBy(() -> r.decidir(Lado.ORIGEN, true, null, 3001L, "oid", AHORA))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("distinto");
    }

    @Test
    @DisplayName("Un reemplazo interno no tiene decisión de origen y nadie se reemplaza a sí mismo")
    void reglasBasicas() {
        assertThatThrownBy(() -> interno().decidir(Lado.ORIGEN, true, null, 3001L, "oid", AHORA))
                .isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> new Reemplazo(1000L, 1001L, 7L, 3002L, 3002L, 1001L, "x"))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("Cancelar y vencer solo afectan solicitudes abiertas")
    void cancelarYVencer() {
        Reemplazo r = interno();
        r.cancelar();
        assertThat(r.getEstado()).isEqualTo(Reemplazo.CANCELADO);
        r.vencer();
        assertThat(r.getEstado()).isEqualTo(Reemplazo.CANCELADO);
        Reemplazo p = entreSucursales();
        p.decidir(Lado.DESTINO, true, null, 3001L, "oid", AHORA);
        p.vencer();
        assertThat(p.getEstado()).isEqualTo(Reemplazo.VENCIDO);
    }
}
