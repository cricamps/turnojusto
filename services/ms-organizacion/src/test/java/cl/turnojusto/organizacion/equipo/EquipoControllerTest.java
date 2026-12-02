package cl.turnojusto.organizacion.equipo;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.turnojusto.organizacion.comun.ManejadorErrores;
import cl.turnojusto.organizacion.equipo.EquipoDtos.EquipoResponse;
import cl.turnojusto.organizacion.seguridad.ConfiguracionSeguridad;
import cl.turnojusto.organizacion.seguridad.ContextoUsuario;
import cl.turnojusto.organizacion.seguridad.ResolutorContexto;
import cl.turnojusto.organizacion.seguridad.Rol;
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

@WebMvcTest(EquipoController.class)
@Import({ConfiguracionSeguridad.class, ManejadorErrores.class})
class EquipoControllerTest {

    private static final String CUERPO = """
            {"sucursalId":1001,"nombre":"Bodega","descripcion":"Recepción de mercadería"}""";
    private static final EquipoResponse BODEGA =
            new EquipoResponse(2005L, 1001L, "Bodega", "Recepción de mercadería", "ACTIVO", null, null, 0L);

    @Autowired
    MockMvc mvc;
    @MockitoBean
    EquipoService servicio;
    @MockitoBean
    ResolutorContexto resolutor;
    @MockitoBean
    JwtDecoder decoder;

    private void comoRol(Rol rol) {
        when(resolutor.resolver(any())).thenReturn(Optional.of(
                new ContextoUsuario("oid", 1L, 1000L, 1001L, null, rol, "Usuario", "u@x.cl")));
    }

    @Test
    @DisplayName("CP-13: el Empleado no puede crear un equipo (403) y el equipo no se crea")
    void empleadoNoCrea() throws Exception {
        comoRol(Rol.EMPLEADO);
        mvc.perform(post("/api/v1/equipos").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isForbidden());
        verify(servicio, never()).crear(any(), any());
    }

    @Test
    @DisplayName("El Administrador crea un equipo (201 con Location)")
    void administradorCrea() throws Exception {
        comoRol(Rol.ADMINISTRADOR);
        when(servicio.crear(any(), any())).thenReturn(BODEGA);
        mvc.perform(post("/api/v1/equipos").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/api/v1/equipos/2005")))
                .andExpect(jsonPath("$.nombre").value("Bodega"));
    }

    @Test
    @DisplayName("Lista, muestra, edita y desactiva equipos")
    void ciclo() throws Exception {
        comoRol(Rol.ADMINISTRADOR);
        when(servicio.listar(any(), isNull())).thenReturn(List.of(BODEGA));
        when(servicio.obtener(any(), eq(2005L))).thenReturn(BODEGA);
        when(servicio.actualizar(any(), eq(2005L), any())).thenReturn(BODEGA);
        when(servicio.cambiarEstado(any(), eq(2005L), eq(false))).thenReturn(BODEGA);
        mvc.perform(get("/api/v1/equipos").with(jwt())).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(2005));
        mvc.perform(get("/api/v1/equipos/2005").with(jwt())).andExpect(status().isOk());
        mvc.perform(put("/api/v1/equipos/2005").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/equipos/2005/desactivar").with(jwt())).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un equipo sin nombre responde 400 (validación del formulario)")
    void sinNombre() throws Exception {
        comoRol(Rol.ADMINISTRADOR);
        mvc.perform(post("/api/v1/equipos").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO.replace("Bodega", "")))
                .andExpect(status().isBadRequest());
    }
}
