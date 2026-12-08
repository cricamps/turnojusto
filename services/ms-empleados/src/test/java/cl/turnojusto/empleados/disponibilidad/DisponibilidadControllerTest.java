package cl.turnojusto.empleados.disponibilidad;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.turnojusto.empleados.comun.ManejadorErrores;
import cl.turnojusto.empleados.seguridad.ConfiguracionSeguridad;
import cl.turnojusto.empleados.seguridad.ContextoUsuario;
import cl.turnojusto.empleados.seguridad.ResolutorContexto;
import cl.turnojusto.empleados.seguridad.Rol;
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

@WebMvcTest(DisponibilidadController.class)
@Import({ConfiguracionSeguridad.class, ManejadorErrores.class})
class DisponibilidadControllerTest {

    @Autowired
    MockMvc mvc;
    @MockitoBean
    DisponibilidadService servicio;
    @MockitoBean
    ResolutorContexto resolutor;
    @MockitoBean
    JwtDecoder decoder;

    private void comoRol(Rol rol) {
        when(resolutor.resolver(any())).thenReturn(Optional.of(
                new ContextoUsuario("oid", 3003L, 1000L, 1001L, 2001L, rol, "Usuario", "u@x.cl")));
    }

    @Test
    @DisplayName("Un Empleado no consulta la disponibilidad de todo el equipo (403)")
    void empleadoNoVeElEquipo() throws Exception {
        comoRol(Rol.EMPLEADO);
        mvc.perform(get("/api/v1/empleados/disponibilidad").with(jwt()).param("equipoId", "2001")
                .param("desde", "2026-12-01").param("hasta", "2026-12-31")).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Sin tipo ni fechas responde 400 con los campos marcados")
    void camposObligatorios() throws Exception {
        comoRol(Rol.EMPLEADO);
        mvc.perform(post("/api/v1/empleados/3003/disponibilidad").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.tipo").value("El tipo es obligatorio"))
                .andExpect(jsonPath("$.campos.fechaDesde").value("La fecha de inicio es obligatoria"));
    }

    @Test
    @DisplayName("CP-30: cualquier rol consulta quiénes no pueden en una fecha y la respuesta no trae tipo ni motivo")
    void noDisponiblesSinDetalle() throws Exception {
        comoRol(Rol.EMPLEADO);
        when(servicio.noDisponibles(any(), any())).thenReturn(java.util.List.of(3010L));
        mvc.perform(get("/api/v1/empleados/disponibilidad/no-disponibles").with(jwt()).param("fecha", "2026-12-04"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fecha").value("2026-12-04"))
                .andExpect(jsonPath("$.empleadoIds[0]").value(3010))
                .andExpect(jsonPath("$.empleadoIds[1]").doesNotExist())
                .andExpect(jsonPath("$.tipo").doesNotExist())
                .andExpect(jsonPath("$.motivo").doesNotExist());
    }

    @Test
    @DisplayName("CP-01: sin token la consulta de no disponibles responde 401")
    void noDisponiblesSinToken() throws Exception {
        mvc.perform(get("/api/v1/empleados/disponibilidad/no-disponibles").param("fecha", "2026-12-04"))
                .andExpect(status().isUnauthorized());
    }
}
