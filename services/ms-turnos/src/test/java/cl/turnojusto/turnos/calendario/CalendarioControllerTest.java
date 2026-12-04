package cl.turnojusto.turnos.calendario;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.turnojusto.turnos.calendario.CalendarioDtos.MiTurnoResponse;
import cl.turnojusto.turnos.calendario.CalendarioDtos.PublicacionResponse;
import cl.turnojusto.turnos.comun.ManejadorErrores;
import cl.turnojusto.turnos.seguridad.ConfiguracionSeguridad;
import cl.turnojusto.turnos.seguridad.ContextoUsuario;
import cl.turnojusto.turnos.seguridad.ResolutorContexto;
import cl.turnojusto.turnos.seguridad.Rol;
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

@WebMvcTest(CalendarioController.class)
@Import({ConfiguracionSeguridad.class, ManejadorErrores.class})
class CalendarioControllerTest {

    private static final String PUBLICACION = """
            {"equipoId":2001,"anio":2026,"mes":12,"propuestaId":77,
             "asignaciones":[{"configTurnoId":5001,"fecha":"2026-12-04","empleadoId":3002}]}""";

    @Autowired
    MockMvc mvc;
    @MockitoBean
    CalendarioService servicio;
    @MockitoBean
    ResolutorContexto resolutor;
    @MockitoBean
    JwtDecoder decoder;

    private void comoRol(Rol rol) {
        when(resolutor.resolver(any())).thenReturn(Optional.of(
                new ContextoUsuario("oid", 3002L, 1000L, 1001L, 2001L, rol, "Usuario", "u@x.cl")));
    }

    @Test
    @DisplayName("CP-34: un Empleado no publica calendarios (403)")
    void empleadoNoPublica() throws Exception {
        comoRol(Rol.EMPLEADO);
        mvc.perform(post("/api/v1/calendarios").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(PUBLICACION))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("El coordinador publica y recibe 201 con la versión")
    void publica() throws Exception {
        comoRol(Rol.COORDINADOR);
        when(servicio.publicar(any(), any())).thenReturn(new PublicacionResponse(900L, 1));
        mvc.perform(post("/api/v1/calendarios").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(PUBLICACION))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.version").value(1));
    }

    @Test
    @DisplayName("Sin asignaciones responde 400")
    void sinAsignaciones() throws Exception {
        comoRol(Rol.COORDINADOR);
        mvc.perform(post("/api/v1/calendarios").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"equipoId\":2001,\"anio\":2026,\"mes\":12,\"asignaciones\":[]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("F9: el Empleado consulta sus turnos del mes")
    void misTurnos() throws Exception {
        comoRol(Rol.EMPLEADO);
        when(servicio.misTurnos(any(), anyInt(), anyInt())).thenReturn(List.of(new MiTurnoResponse(1L,
                LocalDate.of(2026, 12, 4), "Viernes tarde", "17:00", "21:00", 2001L, 1001L, "ASIGNADO", false)));
        mvc.perform(get("/api/v1/calendarios/mis-turnos").with(jwt()).param("anio", "2026").param("mes", "12"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].turno").value("Viernes tarde"));
    }

    @Test
    @DisplayName("Si el mes no está publicado responde 204")
    void noPublicado() throws Exception {
        comoRol(Rol.COORDINADOR);
        when(servicio.publicado(any(), anyLong(), anyInt(), anyInt())).thenReturn(Optional.empty());
        mvc.perform(get("/api/v1/calendarios").with(jwt()).param("equipoId", "2001").param("anio", "2026")
                .param("mes", "12")).andExpect(status().isNoContent());
    }
}
