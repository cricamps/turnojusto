package cl.turnojusto.reportes.reporte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import cl.turnojusto.reportes.comun.RecursoNoEncontradoException;
import cl.turnojusto.reportes.comun.ReglaNegocioException;
import cl.turnojusto.reportes.integracion.FuentesReportes;
import cl.turnojusto.reportes.integracion.FuentesReportes.Cuota;
import cl.turnojusto.reportes.integracion.FuentesReportes.Persona;
import cl.turnojusto.reportes.integracion.FuentesReportes.Sucursal;
import cl.turnojusto.reportes.integracion.FuentesReportes.TurnoPublicado;
import cl.turnojusto.reportes.seguridad.ContextoUsuario;
import cl.turnojusto.reportes.seguridad.Rol;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReporteServiceTest {

    private static final ContextoUsuario ADMIN =
            new ContextoUsuario("oid-a", 1L, 1000L, 1001L, null, Rol.ADMINISTRADOR, "Admin", "a@x.cl");
    private static final ContextoUsuario COORD_MAIPU =
            new ContextoUsuario("oid-m", 3020L, 1000L, 1002L, 2003L, Rol.COORDINADOR, "Marta", "m@x.cl");
    private static final YearMonth DIC = YearMonth.of(2026, 12);

    @Mock
    FuentesReportes fuentes;
    private ReporteService servicio;

    @BeforeEach
    void preparar() {
        servicio = new ReporteService(fuentes);
        when(fuentes.turnosPublicados(any(), any())).thenReturn(List.of(
                new TurnoPublicado(1L, 900L, 77L, 2001L, 1001L, LocalDate.of(2026, 12, 4), 5001L, 1L, 1L, "ASIGNADO", false),
                new TurnoPublicado(2L, 901L, 78L, 2003L, 1002L, LocalDate.of(2026, 12, 5), 5002L, 9L, 9L, "ASIGNADO", false)));
        when(fuentes.reemplazosAprobados(any(), any())).thenReturn(List.of());
        when(fuentes.cuotas(77L)).thenReturn(List.of(new Cuota(1L, 4, 1.0)));
        when(fuentes.cuotas(78L)).thenThrow(new RecursoNoEncontradoException("La propuesta no existe"));
        when(fuentes.directorio()).thenReturn(List.of(new Persona(1L, "Ana", 1001L, 2001L),
                new Persona(9L, "Antonia", 1002L, 2003L)));
        when(fuentes.sucursales()).thenReturn(List.of(new Sucursal(1001L, "Casa Matriz"), new Sucursal(1002L, "Maipú")));
        when(fuentes.equipos()).thenReturn(List.of());
    }

    @Test
    @DisplayName("El Administrador ve la empresa completa y puede filtrar por sucursal")
    void administrador() {
        assertThat(servicio.equidad(ADMIN, DIC, DIC, null).sucursales()).hasSize(2);
        var soloMaipu = servicio.equidad(ADMIN, DIC, DIC, 1002L);
        assertThat(soloMaipu.sucursales()).singleElement().satisfies(s -> assertThat(s.nombre()).isEqualTo("Maipú"));
    }

    @Test
    @DisplayName("CP-03: el Coordinador ve solo su sucursal aunque pida otra")
    void coordinador() {
        var r = servicio.equidad(COORD_MAIPU, DIC, DIC, 1001L);
        assertThat(r.sucursalId()).isEqualTo(1002L);
        assertThat(r.personas()).extracting("nombre").containsExactly("Antonia");
    }

    @Test
    @DisplayName("Si una propuesta ya no existe, el reporte sigue con reparto en partes iguales")
    void propuestaFaltante() {
        var r = servicio.equidad(ADMIN, DIC, DIC, 1002L);
        assertThat(r.personas()).singleElement().satisfies(p -> assertThat(p.cuotaEsperada()).isEqualTo(1.0));
        assertThat(r.avisos()).isNotEmpty();
    }

    @Test
    @DisplayName("Rango inválido: mes final anterior o más de 24 meses")
    void rangoInvalido() {
        assertThatThrownBy(() -> servicio.equidad(ADMIN, DIC, YearMonth.of(2026, 11), null))
                .isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> servicio.equidad(ADMIN, YearMonth.of(2024, 1), DIC, null))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("Sin fechas usa el mes actual")
    void mesActual() {
        var r = servicio.equidad(ADMIN, null, null, null);
        assertThat(r.desde()).isEqualTo(r.hasta());
        assertThat(r.meses()).isEqualTo(1);
    }
}
