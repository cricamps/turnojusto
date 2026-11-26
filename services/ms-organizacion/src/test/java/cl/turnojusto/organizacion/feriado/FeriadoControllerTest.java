package cl.turnojusto.organizacion.feriado;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.turnojusto.organizacion.comun.ManejadorErrores;
import cl.turnojusto.organizacion.feriado.FeriadoDtos.FeriadoResponse;
import cl.turnojusto.organizacion.seguridad.ConfiguracionSeguridad;
import cl.turnojusto.organizacion.seguridad.ContextoUsuario;
import cl.turnojusto.organizacion.seguridad.ResolutorContexto;
import cl.turnojusto.organizacion.seguridad.Rol;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(FeriadoController.class)
@Import({ConfiguracionSeguridad.class, ManejadorErrores.class})
class FeriadoControllerTest {

    @Autowired
    MockMvc mvc;
    @MockitoBean
    FeriadoService servicio;
    @MockitoBean
    ResolutorContexto resolutor;
    @MockitoBean
    JwtDecoder decoder;

    private void comoRol(Rol rol) {
        when(resolutor.resolver(any())).thenReturn(Optional.of(
                new ContextoUsuario("oid", 1L, 1000L, 1001L, 2001L, rol, "Usuario", "u@x.cl")));
    }

    @Test
    @DisplayName("Un Empleado puede ver los feriados de su sucursal")
    void empleadoVe() throws Exception {
        comoRol(Rol.EMPLEADO);
        when(servicio.listar(any(), any(), any(), any())).thenReturn(List.of(new FeriadoResponse(1L,
                LocalDate.of(2026, 12, 25), "Navidad", "NACIONAL", null, null, true, false)));
        mvc.perform(get("/api/v1/feriados").with(jwt()).param("desde", "2026-12-01").param("hasta", "2026-12-31"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].nombre").value("Navidad"));
    }

    @Test
    @DisplayName("Un Empleado no registra ni elimina días especiales (403)")
    void empleadoNoEdita() throws Exception {
        comoRol(Rol.EMPLEADO);
        mvc.perform(post("/api/v1/feriados").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"sucursalId\":1001,\"fecha\":\"2026-12-18\",\"nombre\":\"Inventario\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/feriados/1").with(jwt())).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Sin nombre responde 400")
    void sinNombre() throws Exception {
        comoRol(Rol.COORDINADOR);
        mvc.perform(post("/api/v1/feriados").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sucursalId\":1001,\"fecha\":\"2026-12-18\",\"nombre\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nombre").value("El nombre es obligatorio"));
    }
}
