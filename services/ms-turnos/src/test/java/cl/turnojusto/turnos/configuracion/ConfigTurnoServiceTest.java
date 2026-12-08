package cl.turnojusto.turnos.configuracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.turnojusto.turnos.calendario.AsignacionTurnoRepository;
import cl.turnojusto.turnos.comun.ConflictoException;
import cl.turnojusto.turnos.comun.RecursoNoEncontradoException;
import cl.turnojusto.turnos.comun.ReglaNegocioException;
import cl.turnojusto.turnos.configuracion.ConfigTurnoDtos.ConfigTurnoRequest;
import cl.turnojusto.turnos.configuracion.ConfigTurnoDtos.ConfigTurnoResponse;
import cl.turnojusto.turnos.integracion.ConsultaOrganizacion;
import cl.turnojusto.turnos.integracion.ConsultaOrganizacion.Equipo;
import cl.turnojusto.turnos.integracion.ConsultaOrganizacion.Sucursal;
import cl.turnojusto.turnos.seguridad.ContextoUsuario;
import cl.turnojusto.turnos.seguridad.Rol;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ConfigTurnoServiceTest {

    private static final ContextoUsuario COORD =
            new ContextoUsuario("oid", 3001L, 1000L, 1001L, 2001L, Rol.COORDINADOR, "Carlos", "c@x.cl");
    private static final LocalDate DESDE = LocalDate.of(2026, 12, 1);

    @Mock
    ConfigTurnoRepository repositorio;
    @Mock
    AsignacionTurnoRepository asignaciones;
    @Mock
    ConsultaOrganizacion organizacion;
    @Mock
    CatalogoTurnos catalogo;
    @InjectMocks
    ConfigTurnoService servicio;

    @BeforeEach
    void preparar() {
        when(organizacion.equipo(2001L)).thenReturn(new Equipo(2001L, 1001L, "Soporte", "ACTIVO"));
        when(organizacion.equipo(2003L)).thenReturn(new Equipo(2003L, 1002L, "Cajas Maipú", "ACTIVO"));
        // La sucursal cierra a las 19:00, como en CP-25
        when(organizacion.sucursal(1001L)).thenReturn(new Sucursal(1001L, "Centro", "09:00", "19:00", "ACTIVA"));
        when(repositorio.save(any(ConfigTurno.class))).thenAnswer(i -> i.getArgument(0));
    }

    private static ConfigTurnoRequest viernesTarde(Integer personas) {
        return new ConfigTurnoRequest(2001L, "Viernes tarde", 5, "18:00", "22:00", personas, DESDE, null);
    }

    @Test
    @DisplayName("CP-25: el turno se guarda con la marca 'fuera de horario' si termina después del cierre")
    void cp25FueraDeHorario() {
        ConfigTurnoResponse r = servicio.crear(COORD, viernesTarde(2));

        assertThat(r.fueraDeHorario()).isTrue();
        assertThat(r.sucursalId()).isEqualTo(1001L);
        assertThat(r.personasRequeridas()).isEqualTo(2);
    }

    @Test
    @DisplayName("Un turno dentro del horario de la sucursal no lleva la marca")
    void dentroDeHorario() {
        ConfigTurnoResponse r = servicio.crear(COORD,
                new ConfigTurnoRequest(2001L, "Sábado mañana", 6, "09:00", "14:00", 2, DESDE, null));
        assertThat(r.fueraDeHorario()).isFalse();
    }

    @Test
    @DisplayName("CP-27: no se duplica un turno del mismo día y hora con vigencias que se cruzan (409)")
    void cp27Duplicado() {
        ConfigTurno existente = new ConfigTurno(1000L, 1001L, 2001L);
        existente.definir("Viernes tarde", 5, "18:00", "22:00", 2, DESDE, null, "09:00", "19:00");
        existente.setIdParaPruebas(5001L);
        when(repositorio.findByEquipoIdAndDiaSemanaAndHoraInicioAndActivoTrue(2001L, 5, "18:00"))
                .thenReturn(List.of(existente));

        assertThatThrownBy(() -> servicio.crear(COORD, viernesTarde(2)))
                .isInstanceOf(ConflictoException.class).hasMessage("Ya existe un turno ese día y hora");
        verify(repositorio, never()).save(any());
    }

    @Test
    @DisplayName("Sí se acepta el mismo día y hora si la vigencia anterior ya terminó")
    void vigenciasQueNoSeCruzan() {
        ConfigTurno anterior = new ConfigTurno(1000L, 1001L, 2001L);
        anterior.definir("Viernes tarde", 5, "18:00", "22:00", 2, LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 11, 30), "09:00", "19:00");
        when(repositorio.findByEquipoIdAndDiaSemanaAndHoraInicioAndActivoTrue(2001L, 5, "18:00"))
                .thenReturn(List.of(anterior));

        assertThat(servicio.crear(COORD, viernesTarde(3)).personasRequeridas()).isEqualTo(3);
    }

    @Test
    @DisplayName("CP-03: el coordinador de Centro no configura turnos de un equipo de Maipú")
    void otraSucursal() {
        ConfigTurnoRequest maipu = new ConfigTurnoRequest(2003L, "Viernes", 5, "18:00", "22:00", 2, DESDE, null);
        assertThatThrownBy(() -> servicio.crear(COORD, maipu)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("Un turno usado en un calendario publicado no se edita: se termina su vigencia")
    void noEditaSiSeUsa() {
        ConfigTurno usado = new ConfigTurno(1000L, 1001L, 2001L);
        usado.definir("Viernes tarde", 5, "18:00", "22:00", 2, DESDE, null, "09:00", "19:00");
        when(repositorio.findByIdAndEmpresaId(5001L, 1000L)).thenReturn(Optional.of(usado));
        when(asignaciones.existsByConfigTurnoId(5001L)).thenReturn(true);

        assertThatThrownBy(() -> servicio.actualizar(COORD, 5001L, viernesTarde(3)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("termina su vigencia");

        ConfigTurnoResponse r = servicio.finalizarVigencia(COORD, 5001L, LocalDate.of(2026, 12, 31));
        assertThat(r.vigenteHasta()).isEqualTo(LocalDate.of(2026, 12, 31));
    }

    @Test
    @DisplayName("La hora de término no puede ser igual a la de inicio")
    void horasIguales() {
        ConfigTurnoRequest r = new ConfigTurnoRequest(2001L, "Raro", 5, "18:00", "18:00", 2, DESDE, null);
        assertThatThrownBy(() -> servicio.crear(COORD, r)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("Un turno que cruza la medianoche se marca fuera de horario")
    void cruzaMedianoche() {
        assertThat(ConfigTurno.fueraDeHorario("22:00", "02:00", "09:00", "23:59")).isTrue();
        assertThat(ConfigTurno.fueraDeHorario("08:00", "10:00", "09:00", "19:00")).isTrue();
        assertThat(ConfigTurno.fueraDeHorario("10:00", "19:00", "09:00", "19:00")).isFalse();
    }

    @Test
    @DisplayName("O-4: crear un turno descarta la caché de configuración para que Mis turnos y el calendario lo vean")
    void crearInvalidaLaCache() {
        servicio.crear(COORD, viernesTarde(2));
        org.mockito.Mockito.verify(catalogo).invalidar();
    }
}
