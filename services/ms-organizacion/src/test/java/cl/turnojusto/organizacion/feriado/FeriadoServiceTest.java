package cl.turnojusto.organizacion.feriado;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.turnojusto.organizacion.comun.ConflictoException;
import cl.turnojusto.organizacion.comun.RecursoNoEncontradoException;
import cl.turnojusto.organizacion.comun.ReglaNegocioException;
import cl.turnojusto.organizacion.feriado.FeriadoDtos.DiaEspecialRequest;
import cl.turnojusto.organizacion.feriado.FeriadoDtos.FeriadoResponse;
import cl.turnojusto.organizacion.seguridad.ContextoUsuario;
import cl.turnojusto.organizacion.seguridad.Rol;
import cl.turnojusto.organizacion.sucursal.Sucursal;
import cl.turnojusto.organizacion.sucursal.SucursalRepository;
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
class FeriadoServiceTest {

    private static final ContextoUsuario ADMIN =
            new ContextoUsuario("oid-a", 3000L, 1000L, 1001L, null, Rol.ADMINISTRADOR, "Admin", "a@x.cl");
    private static final ContextoUsuario COORD =
            new ContextoUsuario("oid-c", 3001L, 1000L, 1001L, 2001L, Rol.COORDINADOR, "Carlos", "c@x.cl");
    private static final LocalDate DIA_18 = LocalDate.of(2026, 12, 18);

    @Mock
    FeriadoRepository repositorio;
    @Mock
    SucursalRepository sucursales;

    private FeriadoService servicio;

    @BeforeEach
    void preparar() throws Exception {
        Clock reloj = Clock.fixed(Instant.parse("2026-11-26T12:00:00Z"), ZoneId.of("America/Santiago"));
        servicio = new FeriadoService(repositorio, sucursales, Optional.of(reloj));
        when(sucursales.findByIdAndEmpresaId(1001L, 1000L)).thenReturn(Optional.of(sucursal(1001L, "CL-RM")));
        when(sucursales.findByIdAndEmpresaId(1002L, 1000L)).thenReturn(Optional.of(sucursal(1002L, "CL-RM")));
        when(repositorio.save(any(Feriado.class))).thenAnswer(i -> i.getArgument(0));
    }

    private static Sucursal sucursal(Long id, String region) throws Exception {
        Sucursal s = new Sucursal(1000L);
        s.definir("S" + id, "Sucursal " + id, "Calle 1", "Santiago", region, "09:00", "21:00");
        Field f = Sucursal.class.getDeclaredField("id");
        f.setAccessible(true);
        f.set(s, id);
        return s;
    }

    @Test
    @DisplayName("CP-32: el Administrador registra el 18-12 como día especial solo de Centro")
    void cp32DiaEspecial() {
        FeriadoResponse r = servicio.crearDiaEspecial(ADMIN, new DiaEspecialRequest(1001L, DIA_18, " Inventario "));

        assertThat(r.alcance()).isEqualTo("SUCURSAL");
        assertThat(r.sucursalId()).isEqualTo(1001L);
        assertThat(r.nombre()).isEqualTo("Inventario");
        assertThat(r.editable()).isTrue();
    }

    @Test
    @DisplayName("El Coordinador ve los feriados de su sucursal: nacionales, de su región y sus días especiales")
    void coordinadorVeSuSucursal() {
        Feriado navidad = Feriado.comun("NACIONAL", null, LocalDate.of(2026, 12, 25), "Navidad", true);
        Feriado inventario = Feriado.diaEspecial(1000L, 1001L, DIA_18, "Inventario");
        when(repositorio.comunes(any(), any(), eq("CL-RM"))).thenReturn(List.of(navidad));
        when(repositorio.especiales(1000L, 1001L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(inventario));

        // aunque pida otra sucursal, se usa la suya
        List<FeriadoResponse> lista = servicio.listar(COORD, 1002L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

        assertThat(lista).extracting(FeriadoResponse::fecha).containsExactly(DIA_18, LocalDate.of(2026, 12, 25));
        assertThat(lista.get(1).irrenunciable()).isTrue();
        assertThat(lista.get(1).editable()).isFalse();
        verify(repositorio).especiales(1000L, 1001L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
    }

    @Test
    @DisplayName("Sin sucursal, el Administrador ve todos los regionales y los días especiales de la empresa")
    void administradorSinSucursal() {
        servicio.listar(ADMIN, null, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));
        verify(repositorio).comunes(any(), any(), isNull());
        verify(repositorio).especiales(eq(1000L), isNull(), any(), any());
    }

    @Test
    @DisplayName("No se registra un día especial en una fecha que ya es feriado nacional")
    void yaEsFeriado() {
        Feriado navidad = Feriado.comun("NACIONAL", null, LocalDate.of(2026, 12, 25), "Navidad", true);
        when(repositorio.comunes(LocalDate.of(2026, 12, 25), LocalDate.of(2026, 12, 25), "CL-RM"))
                .thenReturn(List.of(navidad));

        assertThatThrownBy(() -> servicio.crearDiaEspecial(ADMIN,
                new DiaEspecialRequest(1001L, LocalDate.of(2026, 12, 25), "Cierre")))
                .isInstanceOf(ReglaNegocioException.class).hasMessage("Ese día ya es feriado: Navidad");
    }

    @Test
    @DisplayName("No se repite un día especial de la misma sucursal (409)")
    void duplicado() {
        when(repositorio.existsByAlcanceAndSucursalIdAndFecha("SUCURSAL", 1001L, DIA_18)).thenReturn(true);
        assertThatThrownBy(() -> servicio.crearDiaEspecial(ADMIN, new DiaEspecialRequest(1001L, DIA_18, "X")))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    @DisplayName("No se registran días especiales en el pasado")
    void fechaPasada() {
        assertThatThrownBy(() -> servicio.crearDiaEspecial(ADMIN,
                new DiaEspecialRequest(1001L, LocalDate.of(2026, 11, 1), "X")))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("El Coordinador no registra días especiales en otra sucursal")
    void coordinadorOtraSucursal() {
        assertThatThrownBy(() -> servicio.crearDiaEspecial(COORD, new DiaEspecialRequest(1002L, DIA_18, "X")))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verify(repositorio, never()).save(any());
    }

    @Test
    @DisplayName("Solo se eliminan días especiales; un feriado nacional no se puede borrar")
    void eliminar() {
        Feriado especial = Feriado.diaEspecial(1000L, 1001L, DIA_18, "Inventario");
        when(repositorio.findByIdAndEmpresaId(1L, 1000L)).thenReturn(Optional.of(especial));
        when(repositorio.findByIdAndEmpresaId(2L, 1000L)).thenReturn(Optional.empty());

        servicio.eliminar(COORD, 1L);
        verify(repositorio).delete(especial);
        assertThatThrownBy(() -> servicio.eliminar(COORD, 2L)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("Un rango de fechas invertido se rechaza")
    void rangoInvalido() {
        assertThatThrownBy(() -> servicio.listar(ADMIN, null, LocalDate.of(2026, 12, 31), LocalDate.of(2026, 1, 1)))
                .isInstanceOf(ReglaNegocioException.class);
    }
}
