package cl.turnojusto.asignacion.propuesta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.turnojusto.asignacion.comun.RecursoNoEncontradoException;
import cl.turnojusto.asignacion.comun.ReglaNegocioException;
import cl.turnojusto.asignacion.integracion.FuentesAsignacion;
import cl.turnojusto.asignacion.integracion.FuentesAsignacion.CalendarioPublicado;
import cl.turnojusto.asignacion.integracion.FuentesAsignacion.ConfigTurno;
import cl.turnojusto.asignacion.integracion.FuentesAsignacion.Equipo;
import cl.turnojusto.asignacion.integracion.FuentesAsignacion.Feriado;
import cl.turnojusto.asignacion.integracion.FuentesAsignacion.Integrante;
import cl.turnojusto.asignacion.integracion.FuentesAsignacion.Restriccion;
import cl.turnojusto.asignacion.integracion.FuentesAsignacion.SolicitudPublicacion;
import cl.turnojusto.asignacion.propuesta.PropuestaDtos.PropuestaResponse;
import cl.turnojusto.asignacion.seguridad.ContextoUsuario;
import cl.turnojusto.asignacion.seguridad.Rol;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PropuestaServiceTest {

    private static final ContextoUsuario COORD =
            new ContextoUsuario("oid-c", 3001L, 1000L, 1001L, 2001L, Rol.COORDINADOR, "Carlos", "c@x.cl");
    private static final ContextoUsuario COORD_MAIPU =
            new ContextoUsuario("oid-m", 3009L, 1000L, 1002L, 2003L, Rol.COORDINADOR, "Felipe", "f@x.cl");
    private static final LocalDate INGRESO = LocalDate.of(2026, 1, 1);

    @Mock
    PropuestaRepository repositorio;
    @Mock
    FuentesAsignacion fuentes;

    private PropuestaService servicio;

    @BeforeEach
    void preparar() {
        Clock reloj = Clock.fixed(Instant.parse("2026-11-26T12:00:00Z"), ZoneId.of("America/Santiago"));
        servicio = new PropuestaService(repositorio, fuentes, Optional.of(reloj));
        when(fuentes.equipo(2001L)).thenReturn(new Equipo(2001L, 1001L, "Cajas", "ACTIVO"));
        when(fuentes.turnos(2001L)).thenReturn(List.of(
                new ConfigTurno(5001L, "Viernes tarde", 5, "17:00", "21:00", 2, LocalDate.of(2026, 11, 1), null, true)));
        when(fuentes.feriados(eq(1001L), any(), any())).thenReturn(List.of(
                new Feriado(LocalDate.of(2026, 12, 18), "Inventario anual", "SUCURSAL"),
                new Feriado(LocalDate.of(2026, 12, 25), "Navidad", "NACIONAL")));
        when(fuentes.integrantes(2001L)).thenReturn(List.of(
                integrante(3001L), integrante(3002L), integrante(3003L), integrante(3004L)));
        when(fuentes.restricciones(eq(2001L), any(), any())).thenReturn(List.of(
                new Restriccion(3003L, LocalDate.of(2026, 12, 4), LocalDate.of(2026, 12, 4), "NO_PUEDE")));
        when(repositorio.save(any(Propuesta.class))).thenAnswer(i -> conIds(i.getArgument(0)));
        when(repositorio.saveAndFlush(any(Propuesta.class))).thenAnswer(i -> i.getArgument(0));
        when(repositorio.publicadasAnteriores(any(), any(), anyInt())).thenReturn(List.of());
    }

    private static Integrante integrante(Long id) {
        return new Integrante(id, "N" + id, "A" + id, INGRESO, "ACTIVO", null, 2001L);
    }

    private static Propuesta conIds(Propuesta p) {
        p.setIdParaPruebas(77L);
        long i = 1;
        for (PropuestaDetalle d : p.getDetalles()) {
            d.setIdParaPruebas(i++);
        }
        return p;
    }

    @Test
    @DisplayName("CP-04 y CP-32: diciembre omite el día especial (18) y Navidad (25); quedan 2 viernes con 2 personas")
    void generaOmitiendoFeriados() {
        PropuestaResponse r = servicio.generar(COORD, 2001L, 2026, 12);

        assertThat(r.turnosOmitidos()).isEqualTo(2);
        assertThat(r.detalles()).extracting(PropuestaDtos.DetalleResponse::fecha).containsOnly(
                LocalDate.of(2026, 12, 4), LocalDate.of(2026, 12, 11));
        assertThat(r.detalles()).hasSize(4);
        assertThat(r.totalTurnosPersona()).isEqualTo(4);
        assertThat(r.estado()).isEqualTo("GENERADA");
        assertThat(r.cumpleCriterio()).isTrue();
    }

    @Test
    @DisplayName("CP-14: quien registró 'no puede' el 4 de diciembre no queda asignado ese día")
    void respetaRestricciones() {
        PropuestaResponse r = servicio.generar(COORD, 2001L, 2026, 12);

        assertThat(r.detalles()).filteredOn(d -> d.empleadoId() == 3003L)
                .noneMatch(d -> d.fecha().equals(LocalDate.of(2026, 12, 4)));
        assertThat(r.cuotas()).filteredOn(c -> c.empleadoId() == 3003L)
                .extracting(PropuestaDtos.CuotaResponse::capacidad).containsExactly(1);
    }

    @Test
    @DisplayName("Al generar se descarta la propuesta anterior sin publicar del mismo mes")
    void descartaLaAnterior() {
        Propuesta anterior = new Propuesta(1000L, 1001L, 2001L, 2026, 12, "x");
        when(repositorio.findByEmpresaIdAndEquipoIdAndAnioAndMesAndEstadoIn(eq(1000L), eq(2001L), eq(2026), eq(12),
                anyList())).thenReturn(List.of(anterior));

        servicio.generar(COORD, 2001L, 2026, 12);

        assertThat(anterior.getEstado()).isEqualTo("DESCARTADA");
    }

    @Test
    @DisplayName("Usa el déficit del último mes publicado: a quien se le debe un turno recibe uno más")
    void usaDeficitPrevio() {
        Propuesta noviembre = new Propuesta(1000L, 1001L, 2001L, 2026, 11, "x");
        noviembre.agregar(new PropuestaCuota(1000L, 3004L, 4, 2.0, 1, 0, -1.0)); // se le debe 1
        noviembre.agregar(new PropuestaCuota(1000L, 3001L, 4, 2.0, 3, 0, 1.0));  // cubrió 1 de más
        when(repositorio.publicadasAnteriores(1000L, 2001L, 202612)).thenReturn(List.of(noviembre));

        PropuestaResponse r = servicio.generar(COORD, 2001L, 2026, 12);

        assertThat(r.cuotas()).filteredOn(c -> c.empleadoId() == 3004L)
                .extracting(PropuestaDtos.CuotaResponse::deficitPrevio).containsExactly(1.0);
        int asignados3004 = r.cuotas().stream().filter(c -> c.empleadoId() == 3004L).findFirst().orElseThrow().asignados();
        int asignados3001 = r.cuotas().stream().filter(c -> c.empleadoId() == 3001L).findFirst().orElseThrow().asignados();
        assertThat(asignados3004).isGreaterThan(asignados3001);
    }

    @Test
    @DisplayName("No se generan meses que ya pasaron")
    void mesPasado() {
        assertThatThrownBy(() -> servicio.generar(COORD, 2001L, 2026, 10))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("ya pasaron");
    }

    @Test
    @DisplayName("CP-03: un coordinador no genera turnos para un equipo de otra sucursal")
    void otraSucursal() {
        assertThatThrownBy(() -> servicio.generar(COORD_MAIPU, 2001L, 2026, 12))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verify(repositorio, never()).save(any());
    }

    @Test
    @DisplayName("Sin turnos configurados se informa qué hacer")
    void sinTurnos() {
        when(fuentes.turnos(2001L)).thenReturn(List.of());
        assertThatThrownBy(() -> servicio.generar(COORD, 2001L, 2026, 12))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("Configuración de turnos");
    }

    @Test
    @DisplayName("CP-07: el coordinador cambia a una persona; la propuesta queda AJUSTADA y se recalcula la cuota")
    void editaUnTurno() {
        Propuesta p = generarYCapturar();
        PropuestaDetalle d = p.getDetalles().get(0);
        Long otro = List.of(3001L, 3002L, 3004L).stream()
                .filter(id -> p.getDetalles().stream().noneMatch(x -> x.getFecha().equals(d.getFecha())
                        && x.getEmpleadoId().equals(id)))
                .findFirst().orElseThrow();
        Long anterior = d.getEmpleadoId();
        when(repositorio.findByIdAndEmpresaId(77L, 1000L)).thenReturn(Optional.of(p));

        PropuestaResponse r = servicio.editar(COORD, 77L, d.getId(), otro);

        assertThat(r.estado()).isEqualTo("AJUSTADA");
        PropuestaDtos.DetalleResponse editado = r.detalles().stream().filter(x -> x.id().equals(d.getId()))
                .findFirst().orElseThrow();
        assertThat(editado.editadoManual()).isTrue();
        assertThat(editado.empleadoOriginalId()).isEqualTo(anterior);
        int suma = r.cuotas().stream().mapToInt(PropuestaDtos.CuotaResponse::asignados).sum();
        assertThat(suma).isEqualTo(r.detalles().size());
    }

    @Test
    @DisplayName("No se puede asignar a alguien que registró que no puede ese día")
    void edicionConPersonaNoDisponible() {
        Propuesta p = generarYCapturar();
        PropuestaDetalle delCuatro = p.getDetalles().stream()
                .filter(x -> x.getFecha().equals(LocalDate.of(2026, 12, 4))).findFirst().orElseThrow();
        when(repositorio.findByIdAndEmpresaId(77L, 1000L)).thenReturn(Optional.of(p));

        assertThatThrownBy(() -> servicio.editar(COORD, 77L, delCuatro.getId(), 3003L))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no está disponible");
    }

    @Test
    @DisplayName("Publicar envía todas las asignaciones a ms-turnos y deja la propuesta PUBLICADA")
    void publica() {
        Propuesta p = generarYCapturar();
        when(repositorio.findByIdAndEmpresaId(77L, 1000L)).thenReturn(Optional.of(p));
        when(fuentes.publicar(any())).thenReturn(new CalendarioPublicado(900L, 1));

        PropuestaResponse r = servicio.publicar(COORD, 77L);

        ArgumentCaptor<SolicitudPublicacion> enviada = ArgumentCaptor.forClass(SolicitudPublicacion.class);
        verify(fuentes).publicar(enviada.capture());
        assertThat(enviada.getValue().asignaciones()).hasSize(4);
        assertThat(enviada.getValue().propuestaId()).isEqualTo(77L);
        assertThat(r.estado()).isEqualTo("PUBLICADA");
        assertThat(r.calendarioId()).isEqualTo(900L);
        assertThatThrownBy(() -> servicio.publicar(COORD, 77L)).isInstanceOf(ReglaNegocioException.class);
    }

    private Propuesta generarYCapturar() {
        servicio.generar(COORD, 2001L, 2026, 12);
        ArgumentCaptor<Propuesta> guardada = ArgumentCaptor.forClass(Propuesta.class);
        verify(repositorio).save(guardada.capture());
        return guardada.getValue();
    }

    @Test
    @DisplayName("O-9 (D-17): la propuesta del mes se lee de Oracle una sola vez y la caché se descarta al generar")
    void vigenteUsaLaCacheHastaQueCambiaLaPropuesta() {
        Propuesta publicada = new Propuesta(1000L, 1001L, 2001L, 2026, 12, "x");
        publicada.setIdParaPruebas(70L);
        publicada.registrarIndicadores(4, 7, 0.43, 0, 10, 0);
        when(repositorio.findByEmpresaIdAndEquipoIdAndAnioAndMesAndEstadoIn(eq(1000L), eq(2001L), eq(2026), eq(12),
                anyList())).thenReturn(List.of(publicada));

        assertThat(servicio.vigente(COORD, 2001L, 2026, 12)).map(PropuestaResponse::id).contains(70L);
        assertThat(servicio.vigente(COORD, 2001L, 2026, 12)).map(PropuestaResponse::id).contains(70L);
        verify(repositorio, times(1)).findByEmpresaIdAndEquipoIdAndAnioAndMesAndEstadoIn(eq(1000L), eq(2001L),
                eq(2026), eq(12), anyList());

        servicio.generar(COORD, 2001L, 2026, 12);
        servicio.vigente(COORD, 2001L, 2026, 12);
        // generar busca la anterior sin publicar (1) y la lectura siguiente vuelve a Oracle (1)
        verify(repositorio, times(3)).findByEmpresaIdAndEquipoIdAndAnioAndMesAndEstadoIn(eq(1000L), eq(2001L),
                eq(2026), eq(12), anyList());
    }

    @Test
    @DisplayName("O-9 (D-17): la caché no muestra a un coordinador la propuesta de otra sucursal")
    void laCacheRespetaLaVisibilidad() {
        Propuesta publicada = new Propuesta(1000L, 1001L, 2001L, 2026, 12, "x");
        publicada.setIdParaPruebas(70L);
        publicada.registrarIndicadores(4, 7, 0.43, 0, 10, 0);
        when(repositorio.findByEmpresaIdAndEquipoIdAndAnioAndMesAndEstadoIn(eq(1000L), eq(2001L), eq(2026), eq(12),
                anyList())).thenReturn(List.of(publicada));

        assertThat(servicio.vigente(COORD, 2001L, 2026, 12)).isPresent();
        assertThat(servicio.vigente(COORD_MAIPU, 2001L, 2026, 12)).isEmpty();
    }
}
