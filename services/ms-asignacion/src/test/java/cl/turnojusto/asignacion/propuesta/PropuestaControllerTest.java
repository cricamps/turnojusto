package cl.turnojusto.asignacion.propuesta;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.turnojusto.asignacion.comun.ManejadorErrores;
import cl.turnojusto.asignacion.integracion.ClienteServicio.ServicioNoDisponible;
import cl.turnojusto.asignacion.seguridad.ConfiguracionSeguridad;
import cl.turnojusto.asignacion.seguridad.ContextoUsuario;
import cl.turnojusto.asignacion.seguridad.ResolutorContexto;
import cl.turnojusto.asignacion.seguridad.Rol;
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

@WebMvcTest(PropuestaController.class)
@Import({ConfiguracionSeguridad.class, ManejadorErrores.class})
class PropuestaControllerTest {

    @Autowired
    MockMvc mvc;
    @MockitoBean
    PropuestaService servicio;
    @MockitoBean
    ResolutorContexto resolutor;
    @MockitoBean
    JwtDecoder decoder;

    private void comoRol(Rol rol) {
        when(resolutor.resolver(any())).thenReturn(Optional.of(
                new ContextoUsuario("oid", 1L, 1000L, 1001L, 2001L, rol, "Usuario", "u@x.cl")));
    }

    @Test
    @DisplayName("CP-01: sin token no se accede a la API")
    void sinToken() throws Exception {
        mvc.perform(post("/api/v1/propuestas").contentType(MediaType.APPLICATION_JSON)
                .content("{\"equipoId\":2001,\"anio\":2026,\"mes\":12}")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CP-34: un Empleado no puede generar ni publicar turnos (403)")
    void empleadoNoGenera() throws Exception {
        comoRol(Rol.EMPLEADO);
        mvc.perform(post("/api/v1/propuestas").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"equipoId\":2001,\"anio\":2026,\"mes\":12}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/propuestas/1/publicar").with(jwt())).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Mes fuera de rango responde 400 con el campo marcado")
    void mesInvalido() throws Exception {
        comoRol(Rol.COORDINADOR);
        mvc.perform(post("/api/v1/propuestas").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"equipoId\":2001,\"anio\":2026,\"mes\":13}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.mes").value("El mes va de 1 a 12"));
    }

    @Test
    @DisplayName("Si no hay propuesta para el mes responde 204")
    void sinPropuesta() throws Exception {
        comoRol(Rol.COORDINADOR);
        when(servicio.vigente(any(), anyLong(), anyInt(), anyInt())).thenReturn(Optional.empty());
        mvc.perform(get("/api/v1/propuestas").with(jwt()).param("equipoId", "2001").param("anio", "2026")
                .param("mes", "12")).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Si otro microservicio no responde, se informa con 503 y un mensaje claro")
    void servicioNoDisponible() throws Exception {
        comoRol(Rol.COORDINADOR);
        when(servicio.generar(any(), anyLong(), anyInt(), anyInt()))
                .thenThrow(new ServicioNoDisponible("ms-turnos no está disponible; intenta nuevamente en unos segundos"));
        mvc.perform(post("/api/v1/propuestas").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"equipoId\":2001,\"anio\":2026,\"mes\":12}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("ms-turnos no está disponible; intenta nuevamente en unos segundos"));
    }
}
