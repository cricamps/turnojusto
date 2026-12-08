package cl.turnojusto.turnos.reemplazo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.turnojusto.turnos.calendario.AsignacionTurno;
import cl.turnojusto.turnos.calendario.AsignacionTurnoRepository;
import cl.turnojusto.turnos.calendario.Calendario;
import cl.turnojusto.turnos.calendario.HistorialCambio;
import cl.turnojusto.turnos.calendario.HistorialCambioRepository;
import cl.turnojusto.turnos.comun.ConflictoException;
import cl.turnojusto.turnos.comun.RecursoNoEncontradoException;
import cl.turnojusto.turnos.comun.ReglaNegocioException;
import cl.turnojusto.turnos.configuracion.ConfigTurno;
import cl.turnojusto.turnos.configuracion.ConfigTurnoRepository;
import cl.turnojusto.turnos.integracion.ConsultaEmpleados;
import cl.turnojusto.turnos.integracion.ConsultaEmpleados.Persona;
import cl.turnojusto.turnos.outbox.RegistroEventos;
import cl.turnojusto.turnos.reemplazo.Reemplazo.Lado;
import cl.turnojusto.turnos.reemplazo.ReemplazoDtos.DecisionRequest;
import cl.turnojusto.turnos.reemplazo.ReemplazoDtos.SolicitudRequest;
import cl.turnojusto.turnos.seguridad.ContextoUsuario;
import cl.turnojusto.turnos.seguridad.Rol;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReemplazoServiceTest {

    /** Valentina (Casa Matriz, 1001) tiene el viernes 4-12 de 17:00 a 21:00. */
    private static final ContextoUsuario VALENTINA =
            new ContextoUsuario("oid-v", 3002L, 1000L, 1001L, 2001L, Rol.EMPLEADO, "Valentina", "v@x.cl");
    private static final ContextoUsuario COORD_CENTRO =
            new ContextoUsuario("oid-c", 3001L, 1000L, 1001L, 2001L, Rol.COORDINADOR, "Carlos", "c@x.cl");
    private static final ContextoUsuario COORD_MAIPU =
            new ContextoUsuario("oid-m", 3020L, 1000L, 1002L, 2003L, Rol.COORDINADOR, "Marta", "m@x.cl");
    private static final ContextoUsuario OTRA_EMPLEADA =
            new ContextoUsuario("oid-o", 3005L, 1000L, 1001L, 2001L, Rol.EMPLEADO, "Otra", "o@x.cl");
    private static final LocalDate VIERNES_4 = LocalDate.of(2026, 12, 4);

    @Mock
    ReemplazoRepository reemplazos;
    @Mock
    AsignacionTurnoRepository asignaciones;
    @Mock
    ConfigTurnoRepository configuraciones;
    @Mock
    HistorialCambioRepository historial;
    @Mock
    ConsultaEmpleados empleados;
    @Mock
    RegistroEventos eventos;

    private ReemplazoService servicio;
    private AsignacionTurno turno;
    private ConfigTurno viernes;

    private static void id(Object o, Class<?> c, Long valor) throws Exception {
        Field f = c.getDeclaredField("id");
        f.setAccessible(true);
        f.set(o, valor);
    }

    @BeforeEach
    void preparar() throws Exception {
        Clock lunes30 = Clock.fixed(Instant.parse("2026-11-30T13:00:00Z"), ReemplazoService.ZONA);
        servicio = new ReemplazoService(reemplazos, asignaciones, configuraciones, historial, empleados, eventos,
                JsonMapper.builder().build(), lunes30);
        viernes = new ConfigTurno(1000L, 1001L, 2001L);
        viernes.definir("Viernes tarde", 5, "17:00", "21:00", 2, LocalDate.of(2026, 11, 1), null, "09:00", "21:00");
        id(viernes, ConfigTurno.class, 5001L);
        Calendario cal = new Calendario(1000L, 1001L, 2001L, 2026, 12, 1, 77L, "oid-c");
        turno = new AsignacionTurno(1000L, 1001L, 5001L, VIERNES_4, 3002L, false, null);
        cal.agregar(turno);
        id(cal, Calendario.class, 900L);
        id(turno, AsignacionTurno.class, 7L);
        when(asignaciones.findById(7L)).thenReturn(Optional.of(turno));
        when(configuraciones.findById(5001L)).thenReturn(Optional.of(viernes));
        when(configuraciones.findAllById(any())).thenReturn(List.of(viernes));
        when(asignaciones.findAllById(any())).thenReturn(List.of(turno));
        when(empleados.directorio()).thenReturn(List.of(
                new Persona(3002L, "Valentina Rojas", 1001L, 2001L),
                new Persona(3003L, "Matías González", 1001L, 2001L),
                new Persona(3010L, "Antonia Pérez", 1002L, 2003L)));
        when(reemplazos.saveAndFlush(any(Reemplazo.class))).thenAnswer(i -> {
            Reemplazo r = i.getArgument(0);
            if (r.getId() == null) {
                r.setIdParaPruebas(55L);
            }
            return r;
        });
    }

    private Reemplazo guardado(Long reemplazante, Long sucursalReemplazante) {
        Reemplazo r = new Reemplazo(1000L, 1001L, 7L, 3002L, reemplazante, sucursalReemplazante, "Control médico");
        r.setIdParaPruebas(55L);
        when(reemplazos.findById(55L)).thenReturn(Optional.of(r));
        return r;
    }

    @Test
    @DisplayName("F10: la titular pide un reemplazo interno y se registra ReemplazoSolicitado")
    void solicita() {
        var r = servicio.solicitar(VALENTINA, new SolicitudRequest(7L, 3003L, " Control médico "));
        assertThat(r.estado()).isEqualTo(Reemplazo.SOLICITADO);
        assertThat(r.tipo()).isEqualTo(Reemplazo.INTERNO);
        assertThat(r.motivo()).isEqualTo("Control médico");
        assertThat(r.puedoCancelar()).isTrue();
        assertThat(r.puedoDecidir()).isNull();
        verify(eventos).registrar(eq(1000L), eq("ReemplazoSolicitado"), eq(55L), anyMap());
    }

    @Test
    @DisplayName("CP-08/F11: el evento ReemplazoSolicitado lleva el turno y los destinatarios del aviso (solicitante, reemplazante y coordinador)")
    @SuppressWarnings("unchecked")
    void solicitudLlevaDestinatarios() {
        when(empleados.contactos(any(), any())).thenReturn(List.of(
                new ConsultaEmpleados.Contacto(3003L, "Matías González", "matias@demo.cl", "EMPLEADO", 1001L),
                new ConsultaEmpleados.Contacto(3001L, "Carlos Soto", "carlos@demo.cl", "COORDINADOR", 1001L),
                new ConsultaEmpleados.Contacto(3002L, "Valentina Rojas", "valentina@demo.cl", "EMPLEADO", 1001L)));
        servicio.solicitar(VALENTINA, new SolicitudRequest(7L, 3003L, "Control médico"));
        org.mockito.ArgumentCaptor<java.util.Map<String, Object>> datos =
                org.mockito.ArgumentCaptor.forClass(java.util.Map.class);
        verify(eventos).registrar(eq(1000L), eq("ReemplazoSolicitado"), eq(55L), datos.capture());
        assertThat(datos.getValue()).containsEntry("turno", "Viernes tarde").containsEntry("horaInicio", "17:00")
                .containsEntry("motivoSolicitud", "Control médico");
        var destinatarios = (List<java.util.Map<String, Object>>) datos.getValue().get("destinatarios");
        assertThat(destinatarios).extracting(d -> d.get("motivo"))
                .containsExactly("SOLICITANTE", "REEMPLAZANTE", "COORDINADOR");
        assertThat(destinatarios).extracting(d -> d.get("correo"))
                .containsExactly("valentina@demo.cl", "matias@demo.cl", "carlos@demo.cl");
    }

    @Test
    @DisplayName("Otra empleada no puede pedir reemplazo de un turno ajeno (404)")
    void turnoAjeno() {
        assertThatThrownBy(() -> servicio.solicitar(OTRA_EMPLEADA, new SolicitudRequest(7L, 3003L, "x")))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("Solo una solicitud abierta por turno (409)")
    void unaAbierta() {
        when(reemplazos.existsByAsignacionTurnoIdAndEstadoIn(eq(7L), any())).thenReturn(true);
        assertThatThrownBy(() -> servicio.solicitar(VALENTINA, new SolicitudRequest(7L, 3003L, "x")))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    @DisplayName("No se pide reemplazo de un turno que ya empezó")
    void turnoPasado() {
        servicio = new ReemplazoService(reemplazos, asignaciones, configuraciones, historial, empleados, eventos,
                JsonMapper.builder().build(), Clock.fixed(Instant.parse("2026-12-04T20:30:00Z"), ReemplazoService.ZONA));
        assertThatThrownBy(() -> servicio.solicitar(VALENTINA, new SolicitudRequest(7L, 3003L, "x")))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("aún no empieza");
    }

    @Test
    @DisplayName("CP-30: el reemplazante debe estar activo y no tener otro turno que se cruce ese día")
    void reemplazanteValido() {
        assertThatThrownBy(() -> servicio.solicitar(VALENTINA, new SolicitudRequest(7L, 9999L, "x")))
                .isInstanceOf(ReglaNegocioException.class);
        AsignacionTurno otro = new AsignacionTurno(1000L, 1001L, 5001L, VIERNES_4, 3003L, false, null);
        new Calendario(1000L, 1001L, 2001L, 2026, 12, 1, 77L, "o").agregar(otro);
        when(asignaciones.publicadosDe(1000L, 3003L, VIERNES_4, VIERNES_4)).thenReturn(List.of(otro));
        assertThatThrownBy(() -> servicio.solicitar(VALENTINA, new SolicitudRequest(7L, 3003L, "x")))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("se cruza");
    }

    @Test
    @DisplayName("CP-30: no se acepta como reemplazante a quien registró «no puede» ese día (422 «Reemplazante no disponible»)")
    void reemplazanteNoDisponible() {
        when(empleados.noDisponibles(VIERNES_4)).thenReturn(Set.of(3003L));
        assertThatThrownBy(() -> servicio.solicitar(VALENTINA, new SolicitudRequest(7L, 3003L, "x")))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("Reemplazante no disponible");
        verify(reemplazos, never()).saveAndFlush(any());
        verify(eventos, never()).registrar(any(), any(), any(), anyMap());
    }

    @Test
    @DisplayName("CP-30: la restricción de otra persona no impide elegir a quien sí está disponible")
    void otraPersonaNoDisponible() {
        when(empleados.noDisponibles(VIERNES_4)).thenReturn(Set.of(3010L));
        var r = servicio.solicitar(VALENTINA, new SolicitudRequest(7L, 3003L, "Control médico"));
        assertThat(r.estado()).isEqualTo(Reemplazo.SOLICITADO);
    }

    @Test
    @DisplayName("CP-30: si el reemplazante registra «no puede» después de la solicitud, no se puede aprobar y el turno no cambia")
    void noSeApruebaSiDejoDeEstarDisponible() {
        guardado(3003L, 1001L);
        when(empleados.noDisponibles(VIERNES_4)).thenReturn(Set.of(3003L));
        assertThatThrownBy(() -> servicio.decidir(COORD_CENTRO, 55L, true, null))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("Reemplazante no disponible");
        assertThat(turno.getEmpleadoEfectivoId()).isNull();
        verify(historial, never()).save(any());
    }

    @Test
    @DisplayName("CP-08: el coordinador de destino aprueba; el turno pasa a quien lo cubre y queda en el historial")
    void apruebaInterno() {
        guardado(3003L, 1001L);
        var r = servicio.decidir(COORD_CENTRO, 55L, true, null);
        assertThat(r.estado()).isEqualTo(Reemplazo.APROBADO);
        assertThat(turno.getEmpleadoEfectivoId()).isEqualTo(3003L);
        assertThat(turno.getEstado()).isEqualTo("REEMPLAZADO");
        verify(historial).save(any(HistorialCambio.class));
        verify(eventos).registrar(eq(1000L), eq("ReemplazoAprobado"), eq(55L), anyMap());
    }

    @Test
    @DisplayName("CP-33: entre sucursales, con una sola aprobación el turno sigue con la solicitante")
    void parcialNoCambiaTurno() {
        guardado(3010L, 1002L);
        var r = servicio.decidir(COORD_CENTRO, 55L, true, null);
        assertThat(r.estado()).isEqualTo(Reemplazo.APROBACION_PARCIAL);
        assertThat(turno.getEmpleadoEfectivoId()).isNull();
        verify(historial, never()).save(any());
        var fin = servicio.decidir(COORD_MAIPU, 55L, true, null);
        assertThat(fin.estado()).isEqualTo(Reemplazo.APROBADO);
        assertThat(turno.getEmpleadoEfectivoId()).isEqualTo(3010L);
    }

    @Test
    @DisplayName("CP-33: el coordinador de origen ve la solicitud en su bandeja y el de destino también")
    void bandejas() {
        Reemplazo r = guardado(3010L, 1002L);
        when(reemplazos.findTop300ByEmpresaIdOrderByIdDesc(1000L)).thenReturn(List.of(r));
        assertThat(servicio.listar(COORD_MAIPU, true, null)).singleElement()
                .satisfies(x -> assertThat(x.puedoDecidir()).isEqualTo(Lado.ORIGEN));
        assertThat(servicio.listar(COORD_CENTRO, true, null)).singleElement()
                .satisfies(x -> assertThat(x.puedoDecidir()).isEqualTo(Lado.DESTINO));
        assertThat(servicio.listar(OTRA_EMPLEADA, false, null)).isEmpty();
        assertThat(servicio.listar(VALENTINA, true, null)).isEmpty();
        assertThat(servicio.listar(VALENTINA, false, null)).hasSize(1);
    }

    @Test
    @DisplayName("Un coordinador de otra sucursal no decide un reemplazo interno ajeno")
    void otraSucursalNoDecide() {
        guardado(3003L, 1001L);
        assertThatThrownBy(() -> servicio.decidir(COORD_MAIPU, 55L, true, null))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("CP-28: rechazar deja el turno con la solicitante y publica ReemplazoRechazado con el motivo")
    void rechaza() {
        guardado(3003L, 1001L);
        var r = servicio.decidir(COORD_CENTRO, 55L, false, new DecisionRequest("Sin cobertura", null, null));
        assertThat(r.estado()).isEqualTo(Reemplazo.RECHAZADO);
        assertThat(r.destinoComentario()).isEqualTo("Sin cobertura");
        assertThat(turno.getEmpleadoEfectivoId()).isNull();
        verify(eventos).registrar(eq(1000L), eq("ReemplazoRechazado"), eq(55L), anyMap());
    }

    @Test
    @DisplayName("Una versión desactualizada responde 409 (dos coordinadores decidiendo a la vez)")
    void versionDesactualizada() {
        guardado(3003L, 1001L);
        assertThatThrownBy(() -> servicio.decidir(COORD_CENTRO, 55L, true, new DecisionRequest(null, null, 4L)))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    @DisplayName("La solicitante cancela; otra persona no puede")
    void cancela() {
        guardado(3003L, 1001L);
        assertThatThrownBy(() -> servicio.cancelar(COORD_CENTRO, 55L)).isInstanceOf(ReglaNegocioException.class);
        assertThat(servicio.cancelar(VALENTINA, 55L).estado()).isEqualTo(Reemplazo.CANCELADO);
    }

    @Test
    @DisplayName("El proceso programado vence las solicitudes cuyo turno ya empezó")
    void vence() {
        Reemplazo r = guardado(3003L, 1001L);
        when(reemplazos.findByEstadoIn(any())).thenReturn(List.of(r));
        assertThat(servicio.vencerPendientes()).isZero();
        servicio = new ReemplazoService(reemplazos, asignaciones, configuraciones, historial, empleados, eventos,
                JsonMapper.builder().build(), Clock.fixed(Instant.parse("2026-12-04T21:00:00Z"), ReemplazoService.ZONA));
        assertThat(servicio.vencerPendientes()).isEqualTo(1);
        assertThat(r.getEstado()).isEqualTo(Reemplazo.VENCIDO);
        verify(eventos).registrar(eq(1000L), eq("ReemplazoVencido"), anyLong(), anyMap());
    }

    @Test
    @DisplayName("Reportes: los aprobados del período se informan con su tipo")
    void aprobados() {
        Reemplazo r = guardado(3010L, 1002L);
        r.decidir(Lado.DESTINO, true, null, 3001L, "o", null);
        r.decidir(Lado.ORIGEN, true, null, 3020L, "o", null);
        when(asignaciones.reemplazadasEntre(any(), any(), any())).thenReturn(List.of(turno));
        when(reemplazos.findByEmpresaIdAndAsignacionTurnoIdIn(eq(1000L), any())).thenReturn(List.of(r));
        var lista = servicio.aprobados(COORD_CENTRO, java.time.YearMonth.of(2026, 12), java.time.YearMonth.of(2026, 12));
        assertThat(lista).singleElement().satisfies(a -> {
            assertThat(a.tipo()).isEqualTo(Reemplazo.ENTRE_SUCURSALES);
            assertThat(a.reemplazanteId()).isEqualTo(3010L);
        });
    }
}
