package cl.turnojusto.turnos.calendario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.turnojusto.turnos.comun.ConflictoException;
import cl.turnojusto.turnos.comun.RecursoNoEncontradoException;
import cl.turnojusto.turnos.comun.ReglaNegocioException;
import cl.turnojusto.turnos.configuracion.ConfigTurno;
import cl.turnojusto.turnos.configuracion.ConfigTurnoRepository;
import cl.turnojusto.turnos.integracion.ConsultaEmpleados;
import cl.turnojusto.turnos.integracion.ConsultaOrganizacion;
import cl.turnojusto.turnos.outbox.RegistroEventos;
import cl.turnojusto.turnos.reemplazo.Reemplazo;
import cl.turnojusto.turnos.reemplazo.ReemplazoRepository;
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
class LiberacionYReasignacionTest {

    private static final ContextoUsuario COORD =
            new ContextoUsuario("oid-c", 3001L, 1000L, 1001L, 2001L, Rol.COORDINADOR, "Carlos", "c@x.cl");
    private static final ContextoUsuario OTRO_COORD =
            new ContextoUsuario("oid-o", 3020L, 1000L, 1002L, 2003L, Rol.COORDINADOR, "Rosa", "r@x.cl");
    private static final LocalDate FUTURO = LocalDate.now().plusDays(10);

    @Mock
    AsignacionTurnoRepository asignaciones;
    @Mock
    HistorialCambioRepository historial;
    @Mock
    ReemplazoRepository reemplazos;
    @Mock
    CalendarioRepository calendarios;
    @Mock
    ConfigTurnoRepository configuraciones;
    @Mock
    ConsultaOrganizacion organizacion;
    @Mock
    ConsultaEmpleados empleados;
    @Mock
    RegistroEventos eventos;

    private LiberacionService liberacion;
    private CalendarioService calendario;
    private Calendario cajas;
    private AsignacionTurno deValentina;
    private AsignacionTurno cubiertoPorValentina;
    private AsignacionTurno deBodega;

    private static void id(Object o, Class<?> c, Long valor) throws Exception {
        Field f = c.getDeclaredField("id");
        f.setAccessible(true);
        f.set(o, valor);
    }

    @BeforeEach
    void preparar() throws Exception {
        JsonMapper json = JsonMapper.builder().build();
        liberacion = new LiberacionService(asignaciones, historial, reemplazos, json);
        calendario = new CalendarioService(calendarios, asignaciones, historial, configuraciones, organizacion, empleados,
                eventos, json, new cl.turnojusto.turnos.configuracion.CatalogoTurnos(configuraciones, java.util.Optional.empty()));
        cajas = new Calendario(1000L, 1001L, 2001L, FUTURO.getYear(), FUTURO.getMonthValue(), 1, 77L, "oid-c");
        id(cajas, Calendario.class, 900L);
        deValentina = new AsignacionTurno(1000L, 1001L, 5001L, FUTURO, 3002L, false, null);
        cubiertoPorValentina = new AsignacionTurno(1000L, 1001L, 5001L, FUTURO.plusDays(7), 3003L, false, null);
        cubiertoPorValentina.cubrirCon(3002L);
        cajas.agregar(deValentina);
        cajas.agregar(cubiertoPorValentina);
        id(deValentina, AsignacionTurno.class, 7L);
        id(cubiertoPorValentina, AsignacionTurno.class, 8L);
        Calendario bodega = new Calendario(1000L, 1002L, 2003L, FUTURO.getYear(), FUTURO.getMonthValue(), 1, 78L, "oid-o");
        deBodega = new AsignacionTurno(1000L, 1002L, 5002L, FUTURO.plusDays(1), 3002L, false, null);
        bodega.agregar(deBodega);
        id(deBodega, AsignacionTurno.class, 9L);

        ConfigTurno viernes = new ConfigTurno(1000L, 1001L, 2001L);
        viernes.definir("Viernes tarde", 5, "17:00", "21:00", 2, LocalDate.of(2026, 11, 1), null, "09:00", "21:00");
        id(viernes, ConfigTurno.class, 5001L);
        when(configuraciones.findById(5001L)).thenReturn(Optional.of(viernes));
        when(asignaciones.findById(7L)).thenReturn(Optional.of(deValentina));
        when(empleados.integrantes(2001L)).thenReturn(Set.of(3001L, 3003L, 3004L));
    }

    @Test
    @DisplayName("CP-09: al trasladarse, sus turnos futuros del equipo anterior (propios y los que cubría) quedan liberados")
    void trasladoLibera() {
        when(asignaciones.futurosDe(1000L, 3002L, FUTURO))
                .thenReturn(List.of(deValentina, cubiertoPorValentina, deBodega));
        Reemplazo abierto = new Reemplazo(1000L, 1001L, 7L, 3002L, 3004L, 1001L, "Viaje");
        when(reemplazos.findByEmpresaIdAndAsignacionTurnoIdIn(1000L, List.of(7L))).thenReturn(List.of(abierto));

        int n = liberacion.liberar(1000L, 3002L, FUTURO, 2003L, "Traslado a otra sucursal o equipo");

        assertThat(n).isEqualTo(2);
        assertThat(deValentina.getEstado()).isEqualTo("LIBERADO");
        assertThat(cubiertoPorValentina.getEstado()).isEqualTo("LIBERADO");
        assertThat(cubiertoPorValentina.getEmpleadoEfectivoId()).isNull();
        assertThat(deBodega.getEstado()).as("el turno del equipo de destino se conserva").isEqualTo("ASIGNADO");
        assertThat(abierto.getEstado()).isEqualTo(Reemplazo.CANCELADO);
        ArgumentCaptor<HistorialCambio> h = ArgumentCaptor.forClass(HistorialCambio.class);
        verify(historial, org.mockito.Mockito.times(2)).save(h.capture());
        assertThat(h.getAllValues()).extracting(HistorialCambio::getTipoCambio).containsOnly("LIBERACION");
    }

    @Test
    @DisplayName("CP-15: al desactivarse se liberan todos sus turnos futuros; procesar el evento otra vez no cambia nada")
    void desactivacionIdempotente() {
        when(asignaciones.futurosDe(1000L, 3002L, FUTURO)).thenReturn(List.of(deValentina, deBodega));
        assertThat(liberacion.liberar(1000L, 3002L, FUTURO, null, "Desactivación")).isEqualTo(2);
        assertThat(liberacion.liberar(1000L, 3002L, FUTURO, null, "Desactivación")).isZero();
        assertThat(deBodega.getEstado()).isEqualTo("LIBERADO");
    }

    @Test
    @DisplayName("CP-09: el coordinador reasigna un turno liberado a otra persona del equipo y se avisa con TurnoReasignado")
    void reasigna() {
        deValentina.liberar();
        when(asignaciones.publicadosDe(1000L, 3004L, FUTURO, FUTURO)).thenReturn(List.of());
        var r = calendario.reasignar(COORD, 7L, 3004L);
        assertThat(r.estado()).isEqualTo("REEMPLAZADO");
        assertThat(r.empleadoEfectivoId()).isEqualTo(3004L);
        assertThat(deValentina.cubiertoPor()).isEqualTo(3004L);
        verify(eventos).registrar(eq(1000L), eq("TurnoReasignado"), eq(7L), anyMap());
    }

    @Test
    @DisplayName("No se reasigna un turno que no está liberado, a alguien de otro equipo ni desde otra sucursal")
    void reglasDeReasignacion() {
        assertThatThrownBy(() -> calendario.reasignar(COORD, 7L, 3004L)).isInstanceOf(ConflictoException.class);
        deValentina.liberar();
        assertThatThrownBy(() -> calendario.reasignar(COORD, 7L, 3999L)).isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("equipo");
        assertThatThrownBy(() -> calendario.reasignar(OTRO_COORD, 7L, 3004L))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verify(eventos, never()).registrar(any(), any(), any(), anyMap());
    }

    @Test
    @DisplayName("No se reasigna a quien ya tiene otro turno que se cruza ese día")
    void choque() {
        deValentina.liberar();
        AsignacionTurno otro = new AsignacionTurno(1000L, 1001L, 5001L, FUTURO, 3004L, false, null);
        cajas.agregar(otro);
        when(asignaciones.publicadosDe(1000L, 3004L, FUTURO, FUTURO)).thenReturn(List.of(otro));
        assertThatThrownBy(() -> calendario.reasignar(COORD, 7L, 3004L)).isInstanceOf(ConflictoException.class)
                .hasMessageContaining("se cruza");
    }
}
