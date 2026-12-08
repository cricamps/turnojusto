package cl.turnojusto.empleados.disponibilidad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.turnojusto.empleados.comun.ConflictoException;
import cl.turnojusto.empleados.comun.RecursoNoEncontradoException;
import cl.turnojusto.empleados.comun.ReglaNegocioException;
import cl.turnojusto.empleados.disponibilidad.DisponibilidadDtos.DisponibilidadRequest;
import cl.turnojusto.empleados.disponibilidad.DisponibilidadDtos.DisponibilidadResponse;
import cl.turnojusto.empleados.empleado.Empleado;
import cl.turnojusto.empleados.empleado.EmpleadoRepository;
import cl.turnojusto.empleados.seguridad.ContextoUsuario;
import cl.turnojusto.empleados.seguridad.Rol;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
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
class DisponibilidadServiceTest {

    private static final ContextoUsuario MATIAS =
            new ContextoUsuario("oid-m", 3003L, 1000L, 1001L, 2001L, Rol.EMPLEADO, "Matías", "m@x.cl");
    private static final ContextoUsuario COORD =
            new ContextoUsuario("oid-c", 3001L, 1000L, 1001L, 2001L, Rol.COORDINADOR, "Carlos", "c@x.cl");
    private static final ContextoUsuario COORD_MAIPU =
            new ContextoUsuario("oid-f", 3009L, 1000L, 1002L, 2003L, Rol.COORDINADOR, "Felipe", "f@x.cl");
    private static final ContextoUsuario ADMIN =
            new ContextoUsuario("oid-a", 3000L, 1000L, 1001L, null, Rol.ADMINISTRADOR, "Admin", "a@x.cl");
    private static final LocalDate VIERNES_4 = LocalDate.of(2026, 12, 4);

    @Mock
    DisponibilidadRepository repositorio;
    @Mock
    EmpleadoRepository empleados;

    private DisponibilidadService servicio;

    @BeforeEach
    void preparar() throws Exception {
        Clock reloj = Clock.fixed(Instant.parse("2026-11-26T12:00:00Z"), ZoneId.of("America/Santiago"));
        servicio = new DisponibilidadService(repositorio, empleados, Optional.of(reloj));
        Empleado matias = new Empleado(1000L, 1001L, 2001L, "17428230-7", "Matías", "González", "m@x.cl",
                LocalDate.of(2026, 1, 1), Rol.EMPLEADO);
        Field id = Empleado.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(matias, 3003L);
        when(empleados.findByIdAndEmpresaId(3003L, 1000L)).thenReturn(Optional.of(matias));
        when(repositorio.save(any(Disponibilidad.class))).thenAnswer(i -> i.getArgument(0));
    }

    private static DisponibilidadRequest noPuede(LocalDate desde, LocalDate hasta) {
        return new DisponibilidadRequest(desde, hasta, TipoRestriccion.NO_PUEDE, "Examen");
    }

    @Test
    @DisplayName("CP-14: el empleado registra que no puede el viernes 4 desde su propia vista")
    void empleadoRegistraNoPuede() {
        DisponibilidadResponse r = servicio.registrar(MATIAS, 3003L, noPuede(VIERNES_4, VIERNES_4));

        assertThat(r.tipo()).isEqualTo(TipoRestriccion.NO_PUEDE);
        assertThat(r.empleadoId()).isEqualTo(3003L);
        assertThat(r.eliminable()).isTrue();
    }

    @Test
    @DisplayName("Un empleado no registra licencias (las registra su coordinador)")
    void empleadoNoRegistraLicencia() {
        DisponibilidadRequest licencia = new DisponibilidadRequest(VIERNES_4, VIERNES_4, TipoRestriccion.LICENCIA, null);
        assertThatThrownBy(() -> servicio.registrar(MATIAS, 3003L, licencia))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("coordinador");
        assertThat(servicio.registrar(COORD, 3003L, licencia).tipo()).isEqualTo(TipoRestriccion.LICENCIA);
    }

    @Test
    @DisplayName("Un empleado no registra fechas pasadas")
    void empleadoFechaPasada() {
        assertThatThrownBy(() -> servicio.registrar(MATIAS, 3003L,
                noPuede(LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 20))))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("Dos restricciones de la misma persona no se cruzan (409)")
    void cruce() {
        when(repositorio.existeCruce(3003L, VIERNES_4, VIERNES_4.plusDays(2))).thenReturn(true);
        assertThatThrownBy(() -> servicio.registrar(MATIAS, 3003L, noPuede(VIERNES_4, VIERNES_4.plusDays(2))))
                .isInstanceOf(ConflictoException.class);
        verify(repositorio, never()).save(any());
    }

    @Test
    @DisplayName("Fechas invertidas o un rango de más de un año se rechazan")
    void rangoInvalido() {
        assertThatThrownBy(() -> servicio.registrar(COORD, 3003L, noPuede(VIERNES_4, VIERNES_4.minusDays(1))))
                .isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> servicio.registrar(COORD, 3003L, noPuede(VIERNES_4, VIERNES_4.plusYears(2))))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("CP-03: el coordinador de Maipú no ve ni registra la disponibilidad de una persona de Centro")
    void otraSucursal() {
        assertThatThrownBy(() -> servicio.listar(COORD_MAIPU, 3003L)).isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> servicio.registrar(COORD_MAIPU, 3003L, noPuede(VIERNES_4, VIERNES_4)))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("Un empleado solo elimina restricciones que aún no comienzan")
    void eliminar() {
        Disponibilidad futura = new Disponibilidad(1000L, 1001L, 3003L, VIERNES_4, VIERNES_4, TipoRestriccion.NO_PUEDE, null);
        Disponibilidad pasada = new Disponibilidad(1000L, 1001L, 3003L, LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30), TipoRestriccion.VACACIONES, null);
        when(repositorio.findByIdAndEmpresaIdAndEmpleadoId(1L, 1000L, 3003L)).thenReturn(Optional.of(futura));
        when(repositorio.findByIdAndEmpresaIdAndEmpleadoId(2L, 1000L, 3003L)).thenReturn(Optional.of(pasada));

        servicio.eliminar(MATIAS, 3003L, 1L);
        verify(repositorio).delete(futura);
        assertThatThrownBy(() -> servicio.eliminar(MATIAS, 3003L, 2L)).isInstanceOf(ReglaNegocioException.class);
        servicio.eliminar(COORD, 3003L, 2L);
        verify(repositorio).delete(pasada);
    }

    @Test
    @DisplayName("La consulta por equipo del coordinador se limita a su sucursal; la del administrador no")
    void delEquipo() {
        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 12, 31);
        when(repositorio.delEquipo(1000L, 2001L, 1001L, desde, hasta)).thenReturn(List.of(
                new Disponibilidad(1000L, 1001L, 3003L, VIERNES_4, VIERNES_4, TipoRestriccion.NO_PUEDE, null)));

        assertThat(servicio.delEquipo(COORD, 2001L, desde, hasta)).hasSize(1);
        servicio.delEquipo(ADMIN, 2001L, desde, hasta);
        verify(repositorio).delEquipo(any(), any(), isNull(), any(), any());
    }

    @Test
    @DisplayName("CP-30: entrega solo los identificadores de quienes no pueden ese día, de toda la empresa")
    void noDisponiblesDeLaEmpresa() {
        when(repositorio.noDisponiblesEl(1000L, VIERNES_4)).thenReturn(List.of(3003L, 3010L));
        assertThat(servicio.noDisponibles(COORD, VIERNES_4)).containsExactly(3003L, 3010L);
        assertThat(servicio.noDisponibles(MATIAS, VIERNES_4)).containsExactly(3003L, 3010L);
        verify(repositorio, never()).delEquipo(any(), any(), any(), any(), any());
    }
}
