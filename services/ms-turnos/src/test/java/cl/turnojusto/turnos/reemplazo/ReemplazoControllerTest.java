package cl.turnojusto.turnos.reemplazo;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.turnojusto.turnos.comun.ManejadorErrores;
import cl.turnojusto.turnos.reemplazo.ReemplazoDtos.AprobadoResponse;
import cl.turnojusto.turnos.reemplazo.ReemplazoDtos.ReemplazoResponse;
import cl.turnojusto.turnos.seguridad.ConfiguracionSeguridad;
import cl.turnojusto.turnos.seguridad.ContextoUsuario;
import cl.turnojusto.turnos.seguridad.ResolutorContexto;
import cl.turnojusto.turnos.seguridad.Rol;
import java.time.LocalDate;
import java.time.YearMonth;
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

@WebMvcTest(ReemplazoController.class)
@Import({ConfiguracionSeguridad.class, ManejadorErrores.class})
class ReemplazoControllerTest {

    @Autowired
    MockMvc mvc;
    @MockitoBean
    ReemplazoService servicio;
    @MockitoBean
    ResolutorContexto resolutor;
    @MockitoBean
    JwtDecoder decoder;

    private void comoRol(Rol rol) {
        when(resolutor.resolver(any())).thenReturn(Optional.of(
                new ContextoUsuario("oid", 3002L, 1000L, 1001L, 2001L, rol, "Usuario", "u@x.cl")));
    }

    private static ReemplazoResponse respuesta(String estado) {
        return new ReemplazoResponse(55L, estado, "INTERNO", "Control médico", 7L, LocalDate.of(2026, 12, 4),
                "Viernes tarde", "17:00", "21:00", 2001L, 1001L, 3002L, 3003L, 1001L, null, null, null, null, null,
                null, null, null, null, 0L, null, true);
    }

    @Test
    @DisplayName("CP-01: sin token responde 401")
    void sinToken() throws Exception {
        mvc.perform(get("/api/v1/reemplazos")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("F10: un Empleado pide un reemplazo y recibe 201")
    void solicita() throws Exception {
        comoRol(Rol.EMPLEADO);
        when(servicio.solicitar(any(), any())).thenReturn(respuesta("SOLICITADO"));
        mvc.perform(post("/api/v1/reemplazos").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"asignacionId\":7,\"reemplazanteId\":3003,\"motivo\":\"Control médico\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("SOLICITADO"));
    }

    @Test
    @DisplayName("Sin motivo responde 400")
    void sinMotivo() throws Exception {
        comoRol(Rol.EMPLEADO);
        mvc.perform(post("/api/v1/reemplazos").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"asignacionId\":7,\"reemplazanteId\":3003,\"motivo\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("CP-02: un Empleado no puede aprobar reemplazos (403)")
    void empleadoNoAprueba() throws Exception {
        comoRol(Rol.EMPLEADO);
        mvc.perform(post("/api/v1/reemplazos/55/aprobar").with(jwt())).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("F10: el coordinador aprueba sin cuerpo y rechaza con motivo")
    void decide() throws Exception {
        comoRol(Rol.COORDINADOR);
        when(servicio.decidir(any(), eq(55L), anyBoolean(), any())).thenReturn(respuesta("APROBADO"));
        mvc.perform(post("/api/v1/reemplazos/55/aprobar").with(jwt())).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("APROBADO"));
        when(servicio.decidir(any(), eq(55L), eq(false), any())).thenReturn(respuesta("RECHAZADO"));
        mvc.perform(post("/api/v1/reemplazos/55/rechazar").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comentario\":\"No hay cobertura ese día\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("RECHAZADO"));
    }

    @Test
    @DisplayName("CP-29: rechazar sin motivo responde 400 y la solicitud no se toca")
    void rechazoSinMotivo() throws Exception {
        comoRol(Rol.COORDINADOR);
        for (String cuerpo : new String[] {"{}", "{\"comentario\":\"   \"}"}) {
            mvc.perform(post("/api/v1/reemplazos/55/rechazar").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                            .content(cuerpo))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.campos.comentario").value("Indica el motivo del rechazo"));
        }
        verify(servicio, never()).decidir(any(), eq(55L), eq(false), any());
    }

    @Test
    @DisplayName("La bandeja se pide con bandeja=true")
    void bandeja() throws Exception {
        comoRol(Rol.COORDINADOR);
        when(servicio.listar(any(), eq(true), any())).thenReturn(List.of(respuesta("SOLICITADO")));
        mvc.perform(get("/api/v1/reemplazos").param("bandeja", "true").with(jwt()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(55));
    }

    @Test
    @DisplayName("Reportes: aprobados por rango de meses (formato AAAA-MM)")
    void aprobados() throws Exception {
        comoRol(Rol.ADMINISTRADOR);
        when(servicio.aprobados(any(), eq(YearMonth.of(2026, 11)), eq(YearMonth.of(2026, 12))))
                .thenReturn(List.of(new AprobadoResponse(7L, 3002L, 3003L, "INTERNO", 1001L, 1001L)));
        mvc.perform(get("/api/v1/reemplazos/aprobados").param("desde", "2026-11").param("hasta", "2026-12").with(jwt()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].reemplazanteId").value(3003));
        verify(servicio).aprobados(any(), eq(YearMonth.of(2026, 11)), eq(YearMonth.of(2026, 12)));
    }
}
