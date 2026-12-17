package cl.turnojusto.organizacion.plataforma;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.turnojusto.organizacion.comun.ManejadorErrores;
import cl.turnojusto.organizacion.seguridad.ConfiguracionSeguridad;
import cl.turnojusto.organizacion.seguridad.ResolutorContexto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PlataformaController.class)
@Import({ConfiguracionSeguridad.class, ManejadorErrores.class})
@TestPropertySource(properties = "tj.plataforma.oids=op-1")
class PlataformaControllerTest {

    private static final String CUERPO = """
            {"rut":"76123456-K","razonSocial":"Nueva SpA","correoContacto":"contacto@nueva.cl",
             "sucursal":{"codigo":"CT01","nombre":"Centro","direccion":"Calle 1","comuna":"Santiago",
                         "regionCodigo":"13","horaApertura":"08:00","horaCierre":"20:00"},
             "administrador":{"rut":"12345678-5","nombres":"Ana","apellidos":"Soto","correo":"ana@nueva.cl"}}""";

    @Autowired
    MockMvc mvc;
    @MockitoBean
    PlataformaService servicio;
    @MockitoBean
    ResolutorContexto resolutor;
    @MockitoBean
    JwtDecoder decoder;

    @Test
    @DisplayName("F02: el operador de plataforma crea empresa, sucursal y administrador (201)")
    void operadorCrea() throws Exception {
        when(servicio.alta(any(), any(), any())).thenReturn(new AltaResponse(10L, 20L));
        mvc.perform(post("/api/v1/plataforma/empresas").with(jwt().jwt(j -> j.claim("oid", "op-1")))
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.empresaId").value(10))
                .andExpect(jsonPath("$.sucursalId").value(20));
    }

    @Test
    @DisplayName("F02: una cuenta que no es operadora recibe 403 y no toca nada")
    void noOperadorNoCrea() throws Exception {
        mvc.perform(post("/api/v1/plataforma/empresas").with(jwt().jwt(j -> j.claim("oid", "otro")))
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isForbidden());
        verify(servicio, never()).alta(any(), any(), any());
    }
}
