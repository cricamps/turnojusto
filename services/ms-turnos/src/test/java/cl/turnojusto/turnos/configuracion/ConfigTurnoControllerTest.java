package cl.turnojusto.turnos.configuracion;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.turnojusto.turnos.comun.ConflictoException;
import cl.turnojusto.turnos.comun.ManejadorErrores;
import cl.turnojusto.turnos.seguridad.ConfiguracionSeguridad;
import cl.turnojusto.turnos.seguridad.ContextoUsuario;
import cl.turnojusto.turnos.seguridad.ResolutorContexto;
import cl.turnojusto.turnos.seguridad.Rol;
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

@WebMvcTest(ConfigTurnoController.class)
@Import({ConfiguracionSeguridad.class, ManejadorErrores.class})
class ConfigTurnoControllerTest {

    private static final String CUERPO = """
            {"equipoId":2001,"nombre":"Viernes tarde","diaSemana":5,"horaInicio":"18:00","horaFin":"22:00",
             "personasRequeridas":2,"vigenteDesde":"2026-12-01"}""";

    @Autowired
    MockMvc mvc;
    @MockitoBean
    ConfigTurnoService servicio;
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
        mvc.perform(get("/api/v1/turnos/config")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CP-34: un Empleado no configura turnos (403)")
    void empleado() throws Exception {
        comoRol(Rol.EMPLEADO);
        mvc.perform(post("/api/v1/turnos/config").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("CP-26: 0 personas por turno responde 400 y no se crea")
    void ceroPersonas() throws Exception {
        comoRol(Rol.COORDINADOR);
        mvc.perform(post("/api/v1/turnos/config").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO.replace("\"personasRequeridas\":2", "\"personasRequeridas\":0")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.personasRequeridas").value("Debe ser entre 1 y 20 personas"));
        verify(servicio, never()).crear(any(), any());
    }

    @Test
    @DisplayName("CP-26: 21 personas por turno responde 400")
    void veintiunPersonas() throws Exception {
        comoRol(Rol.COORDINADOR);
        mvc.perform(post("/api/v1/turnos/config").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO.replace("\"personasRequeridas\":2", "\"personasRequeridas\":21")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Hora con formato inválido responde 400")
    void horaInvalida() throws Exception {
        comoRol(Rol.COORDINADOR);
        mvc.perform(post("/api/v1/turnos/config").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO.replace("22:00", "25:00")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.horaFin").value("Usa el formato HH:MM"));
    }

    @Test
    @DisplayName("CP-27: el duplicado responde 409 con el mensaje del plan")
    void duplicado() throws Exception {
        comoRol(Rol.COORDINADOR);
        when(servicio.crear(any(), any())).thenThrow(new ConflictoException("Ya existe un turno ese día y hora"));
        mvc.perform(post("/api/v1/turnos/config").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya existe un turno ese día y hora"));
    }
}
