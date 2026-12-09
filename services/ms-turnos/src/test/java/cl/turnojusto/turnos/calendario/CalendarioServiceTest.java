package cl.turnojusto.turnos.calendario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.turnojusto.turnos.calendario.CalendarioDtos.AsignacionRequest;
import cl.turnojusto.turnos.calendario.CalendarioDtos.PublicacionRequest;
import cl.turnojusto.turnos.calendario.CalendarioDtos.PublicacionResponse;
import cl.turnojusto.turnos.comun.RecursoNoEncontradoException;
import cl.turnojusto.turnos.comun.ReglaNegocioException;
import cl.turnojusto.turnos.configuracion.CatalogoTurnos;
import cl.turnojusto.turnos.configuracion.ConfigTurno;
import cl.turnojusto.turnos.configuracion.ConfigTurnoRepository;
import cl.turnojusto.turnos.integracion.ConsultaEmpleados;
import cl.turnojusto.turnos.integracion.ConsultaOrganizacion;
import cl.turnojusto.turnos.integracion.ConsultaOrganizacion.Equipo;
import cl.turnojusto.turnos.outbox.RegistroEventos;
import cl.turnojusto.turnos.seguridad.ContextoUsuario;
import cl.turnojusto.turnos.seguridad.Rol;
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CalendarioServiceTest {

    private static final ContextoUsuario COORD =
            new ContextoUsuario("oid-c", 3001L, 1000L, 1001L, 2001L, Rol.COORDINADOR, "Carlos", "c@x.cl");
    private static final ContextoUsuario EMPLEADA =
            new ContextoUsuario("oid-e", 3002L, 1000L, 1001L, 2001L, Rol.EMPLEADO, "Valentina", "v@x.cl");
    private static final LocalDate VIERNES_4 = LocalDate.of(2026, 12, 4);

    @Mock
    CalendarioRepository calendarios;
    @Mock
    AsignacionTurnoRepository asignaciones;
    @Mock
    HistorialCambioRepository historial;
    @Mock
    ConfigTurnoRepository configuraciones;
    @Mock
    ConsultaOrganizacion organizacion;
    @Mock
    ConsultaEmpleados empleados;
    @Mock
    RegistroEventos eventos;

    private CalendarioService servicio;
    private ConfigTurno viernes;

    @BeforeEach
    void preparar() throws Exception {
        servicio = new CalendarioService(calendarios, asignaciones, historial, configuraciones, organizacion, empleados,
                eventos, JsonMapper.builder().build(), new CatalogoTurnos(configuraciones, java.util.Optional.empty()));
        viernes = new ConfigTurno(1000L, 1001L, 2001L);
        viernes.definir("Viernes tarde", 5, "17:00", "21:00", 2, LocalDate.of(2026, 11, 1), null, "09:00", "21:00");
        Field id = ConfigTurno.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(viernes, 5001L);
        when(organizacion.equipo(2001L)).thenReturn(new Equipo(2001L, 1001L, "Cajas", "ACTIVO"));
        when(configuraciones.findByEmpresaIdAndEquipoIdOrderByDiaSemanaAscHoraInicioAsc(1000L, 2001L))
                .thenReturn(List.of(viernes));
        when(empleados.integrantes(2001L)).thenReturn(Set.of(3001L, 3002L, 3003L));
        when(calendarios.saveAndFlush(any(Calendario.class))).thenAnswer(i -> {
            Calendario c = i.getArgument(0);
            if (c.getId() == null) {
                c.setIdParaPruebas(900L);
            }
            return c;
        });
    }

    private static PublicacionRequest solicitud(Long originalDelSegundo) {
        return new PublicacionRequest(2001L, 2026, 12, 77L, List.of(
                new AsignacionRequest(5001L, VIERNES_4, 3001L, false, null, null),
                new AsignacionRequest(5001L, VIERNES_4, 3002L, false, null, originalDelSegundo)));
    }

    @Test
    @DisplayName("CP-07: publica la versión 1, registra la publicación y emite TurnoPublicado una sola vez")
    void publicaVersionUno() {
        when(calendarios.ultimaVersion(2001L, 2026, 12)).thenReturn(0);

        PublicacionResponse r = servicio.publicar(COORD, solicitud(null));

        assertThat(r.version()).isEqualTo(1);
        ArgumentCaptor<HistorialCambio> h = ArgumentCaptor.forClass(HistorialCambio.class);
        verify(historial, times(1)).save(h.capture());
        assertThat(h.getValue().getTipoCambio()).isEqualTo("PUBLICACION");
        assertThat(h.getValue().getRealizadoPor()).isEqualTo("oid-c");
        verify(eventos, times(1)).registrar(eq(1000L), eq("TurnoPublicado"), eq(900L), anyMap());
    }

    @Test
    @DisplayName("CP-07: un cambio manual del coordinador queda en el historial con el valor anterior")
    void registraEdicion() {
        servicio.publicar(COORD, solicitud(3003L));

        ArgumentCaptor<HistorialCambio> h = ArgumentCaptor.forClass(HistorialCambio.class);
        verify(historial, times(2)).save(h.capture());
        HistorialCambio edicion = h.getAllValues().get(1);
        assertThat(edicion.getTipoCambio()).isEqualTo("EDICION");
        assertThat(edicion.getValorAnterior()).contains("\"empleadoId\":3003");
        assertThat(edicion.getValorNuevo()).contains("\"empleadoId\":3002");
    }

    @Test
    @DisplayName("Una nueva publicación del mismo mes crea la versión 2 y deja la anterior REEMPLAZADA")
    void nuevaVersion() {
        Calendario anterior = new Calendario(1000L, 1001L, 2001L, 2026, 12, 1, 70L, "x");
        anterior.setIdParaPruebas(800L);
        when(calendarios.findByEmpresaIdAndEquipoIdAndAnioAndMesAndEstado(1000L, 2001L, 2026, 12, "PUBLICADO"))
                .thenReturn(Optional.of(anterior));
        when(calendarios.ultimaVersion(2001L, 2026, 12)).thenReturn(1);

        PublicacionResponse r = servicio.publicar(COORD, solicitud(null));

        assertThat(r.version()).isEqualTo(2);
        assertThat(anterior.getEstado()).isEqualTo("REEMPLAZADO");
    }

    @Test
    @DisplayName("No publica a una persona que no es del equipo ni una fecha que no corresponde al turno")
    void validaAsignaciones() {
        PublicacionRequest mala = new PublicacionRequest(2001L, 2026, 12, 77L, List.of(
                new AsignacionRequest(5001L, LocalDate.of(2026, 12, 5), 3999L, false, null, null)));

        assertThatThrownBy(() -> servicio.publicar(COORD, mala)).isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("no corresponde al turno").hasMessageContaining("no pertenece al equipo");
        verify(calendarios, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Un coordinador no publica en un equipo de otra sucursal")
    void otraSucursal() {
        ContextoUsuario maipu = new ContextoUsuario("oid-m", 3009L, 1000L, 1002L, 2003L, Rol.COORDINADOR, "F", "f@x.cl");
        assertThatThrownBy(() -> servicio.publicar(maipu, solicitud(null)))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("F9: Mis turnos muestra los turnos publicados de la persona con su horario")
    void misTurnos() {
        Calendario c = new Calendario(1000L, 1001L, 2001L, 2026, 12, 1, 77L, "x");
        AsignacionTurno a = new AsignacionTurno(1000L, 1001L, 5001L, VIERNES_4, 3002L, false, null);
        c.agregar(a);
        when(asignaciones.publicadosDe(1000L, 3002L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(a));
        var lista = servicio.misTurnos(EMPLEADA, 2026, 12);

        assertThat(lista).singleElement().satisfies(t -> {
            assertThat(t.turno()).isEqualTo("Viernes tarde");
            assertThat(t.horaInicio()).isEqualTo("17:00");
            assertThat(t.fecha()).isEqualTo(VIERNES_4);
        });
    }

    @Test
    @DisplayName("Un empleado solo ve el calendario de su propio equipo")
    void visibilidadEmpleado() {
        Calendario otroEquipo = new Calendario(1000L, 1001L, 2002L, 2026, 12, 1, 77L, "x");
        when(calendarios.publicadoConAsignaciones(1000L, 2002L, 2026, 12)).thenReturn(Optional.of(otroEquipo));
        assertThat(servicio.publicado(EMPLEADA, 2002L, 2026, 12)).isEmpty();
    }

    @Test
    @DisplayName("F11: turnos publicados del rango para reportes; cada turno suma a quien lo cubre")
    void publicadosParaReportes() {
        Calendario cal = new Calendario(1000L, 1001L, 2001L, 2026, 12, 1, 77L, "oid-c");
        AsignacionTurno t = new AsignacionTurno(1000L, 1001L, 5001L, VIERNES_4, 3002L, false, null);
        cal.agregar(t);
        t.cubrirCon(3003L);
        when(asignaciones.publicadasEntre(1000L, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(t));
        var lista = servicio.publicadosEntre(COORD, java.time.YearMonth.of(2026, 11), java.time.YearMonth.of(2026, 12));
        assertThat(lista).singleElement().satisfies(x -> {
            assertThat(x.empleadoId()).isEqualTo(3002L);
            assertThat(x.cubiertoPor()).isEqualTo(3003L);
            assertThat(x.propuestaId()).isEqualTo(77L);
        });
        assertThatThrownBy(() -> servicio.publicadosEntre(COORD, java.time.YearMonth.of(2026, 12),
                java.time.YearMonth.of(2026, 11))).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("O-4: Mis turnos lee la configuración del equipo una sola vez en 5 minutos (caché por equipo)")
    void misTurnosUsaLaCache() {
        Calendario c = new Calendario(1000L, 1001L, 2001L, 2026, 12, 1, 77L, "x");
        AsignacionTurno a = new AsignacionTurno(1000L, 1001L, 5001L, VIERNES_4, 3002L, false, null);
        c.agregar(a);
        when(asignaciones.publicadosDe(1000L, 3002L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(a));

        servicio.misTurnos(EMPLEADA, 2026, 12);
        servicio.misTurnos(EMPLEADA, 2026, 12);
        servicio.misTurnos(EMPLEADA, 2026, 12);

        verify(configuraciones, org.mockito.Mockito.times(1))
                .findByEmpresaIdAndEquipoIdOrderByDiaSemanaAscHoraInicioAsc(1000L, 2001L);
        verify(configuraciones, never()).findAllById(any());
    }

    @Test
    @DisplayName("O-5: el calendario publicado se lee con sus asignaciones en una sola consulta")
    void calendarioEnUnaConsulta() {
        Calendario cal = new Calendario(1000L, 1001L, 2001L, 2026, 12, 1, 77L, "x");
        cal.agregar(new AsignacionTurno(1000L, 1001L, 5001L, VIERNES_4, 3002L, false, null));
        when(calendarios.publicadoConAsignaciones(1000L, 2001L, 2026, 12)).thenReturn(Optional.of(cal));

        var r = servicio.publicado(COORD, 2001L, 2026, 12);

        assertThat(r).isPresent();
        assertThat(r.get().asignaciones()).singleElement().satisfies(x -> assertThat(x.turno()).isEqualTo("Viernes tarde"));
        verify(calendarios, never()).findByEmpresaIdAndEquipoIdAndAnioAndMesAndEstado(any(), any(), any(), any(), any());
    }
}
