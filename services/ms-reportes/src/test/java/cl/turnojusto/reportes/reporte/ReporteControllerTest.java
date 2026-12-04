package cl.turnojusto.reportes.reporte;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.turnojusto.reportes.comun.ManejadorErrores;
import cl.turnojusto.reportes.reporte.ReporteDtos.Consolidado;
import cl.turnojusto.reportes.reporte.ReporteDtos.ReporteEquidad;
import cl.turnojusto.reportes.seguridad.ConfiguracionSeguridad;
import cl.turnojusto.reportes.seguridad.ContextoUsuario;
import cl.turnojusto.reportes.seguridad.ResolutorContexto;
import cl.turnojusto.reportes.seguridad.Rol;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ReporteController.class)
@Import({ConfiguracionSeguridad.class, ManejadorErrores.class, ExportadorExcel.class})
class ReporteControllerTest {

    private static final YearMonth NOV = YearMonth.of(2026, 11);
    private static final YearMonth DIC = YearMonth.of(2026, 12);

    @Autowired
    MockMvc mvc;
    @MockitoBean
    ReporteService servicio;
    @MockitoBean
    ResolutorContexto resolutor;
    @MockitoBean
    JwtDecoder decoder;

    private void comoRol(Rol rol) {
        when(resolutor.resolver(any())).thenReturn(Optional.of(
                new ContextoUsuario("oid", 3001L, 1000L, 1001L, 2001L, rol, "Usuario", "u@x.cl")));
    }

    private static ReporteEquidad vacio() {
        return new ReporteEquidad(NOV, DIC, 2, null, OffsetDateTime.now(),
                new Consolidado(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, false), List.of(), List.of(), List.of(), List.of());
    }

    @Test
    @DisplayName("CP-01: sin token responde 401")
    void sinToken() throws Exception {
        mvc.perform(get("/api/v1/reportes/equidad")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CP-34: un Empleado no ve reportes (403)")
    void empleado() throws Exception {
        comoRol(Rol.EMPLEADO);
        mvc.perform(get("/api/v1/reportes/equidad").with(jwt())).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("El Coordinador obtiene el reporte del rango pedido")
    void reporte() throws Exception {
        comoRol(Rol.COORDINADOR);
        when(servicio.equidad(any(), eq(NOV), eq(DIC), any())).thenReturn(vacio());
        mvc.perform(get("/api/v1/reportes/equidad").param("desde", "2026-11").param("hasta", "2026-12").with(jwt()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.meses").value(2))
                .andExpect(jsonPath("$.desde").value("2026-11"));
    }

    @Test
    @DisplayName("F11: la exportación entrega un .xlsx como adjunto")
    void excel() throws Exception {
        comoRol(Rol.ADMINISTRADOR);
        when(servicio.equidad(any(), eq(NOV), eq(DIC), any())).thenReturn(vacio());
        mvc.perform(get("/api/v1/reportes/equidad/excel").param("desde", "2026-11").param("hasta", "2026-12").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(ReporteController.XLSX))
                .andExpect(header().string("Content-Disposition",
                        Matchers.containsString("TurnoJusto_equidad_2026-11_2026-12.xlsx")));
    }
}
