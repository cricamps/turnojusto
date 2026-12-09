package cl.turnojusto.turnos.configuracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Caché de configuración de turnos (optimización O-4 del Sprint 4). */
class CatalogoTurnosTest {

    private final ConfigTurnoRepository repositorio = mock(ConfigTurnoRepository.class);
    private final MutableClock reloj = new MutableClock(Instant.parse("2026-12-08T12:00:00Z"));
    private CatalogoTurnos catalogo;

    @BeforeEach
    void preparar() throws Exception {
        catalogo = new CatalogoTurnos(repositorio, Optional.of(reloj));
        ConfigTurno viernes = new ConfigTurno(1000L, 1001L, 2001L);
        viernes.definir("Viernes tarde", 5, "17:00", "21:00", 2, LocalDate.of(2026, 11, 1), null, "09:00", "21:00");
        var id = ConfigTurno.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(viernes, 5001L);
        when(repositorio.findByEmpresaIdAndEquipoIdOrderByDiaSemanaAscHoraInicioAsc(1000L, 2001L)).thenReturn(List.of(viernes));
    }

    @Test
    @DisplayName("O-4: dentro de los 5 minutos la configuración del equipo no se vuelve a leer de la base de datos")
    void reutiliza() {
        catalogo.delEquipo(1000L, 2001L);
        reloj.avanzar(240);
        assertThat(catalogo.porId(1000L, Set.of(2001L))).containsKey(5001L);
        verify(repositorio, times(1)).findByEmpresaIdAndEquipoIdOrderByDiaSemanaAscHoraInicioAsc(1000L, 2001L);
    }

    @Test
    @DisplayName("O-4: pasados los 5 minutos se vuelve a leer")
    void vence() {
        catalogo.delEquipo(1000L, 2001L);
        reloj.avanzar(301);
        catalogo.delEquipo(1000L, 2001L);
        verify(repositorio, times(2)).findByEmpresaIdAndEquipoIdOrderByDiaSemanaAscHoraInicioAsc(1000L, 2001L);
    }

    @Test
    @DisplayName("O-4: un cambio en la configuración descarta la caché")
    void invalida() {
        catalogo.delEquipo(1000L, 2001L);
        catalogo.invalidar();
        catalogo.delEquipo(1000L, 2001L);
        verify(repositorio, times(2)).findByEmpresaIdAndEquipoIdOrderByDiaSemanaAscHoraInicioAsc(1000L, 2001L);
    }

    @Test
    @DisplayName("O-4: la caché separa empresas: el mismo equipo de otra empresa no se mezcla")
    void separaEmpresas() {
        when(repositorio.findByEmpresaIdAndEquipoIdOrderByDiaSemanaAscHoraInicioAsc(2000L, 2001L)).thenReturn(List.of());
        assertThat(catalogo.delEquipo(1000L, 2001L)).hasSize(1);
        assertThat(catalogo.delEquipo(2000L, 2001L)).isEmpty();
    }

    /** Reloj que se puede adelantar en las pruebas. */
    static final class MutableClock extends Clock {
        private Instant ahora;

        MutableClock(Instant inicio) {
            this.ahora = inicio;
        }

        void avanzar(long segundos) {
            ahora = ahora.plusSeconds(segundos);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return ahora;
        }
    }
}
