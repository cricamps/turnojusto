package cl.turnojusto.empleados.plataforma;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.turnojusto.empleados.empleado.Empleado;
import cl.turnojusto.empleados.empleado.EmpleadoRepository;
import cl.turnojusto.empleados.seguridad.ConfiguracionSeguridad;
import cl.turnojusto.empleados.seguridad.ResolutorContexto;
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

@WebMvcTest(PlataformaEmpleadosController.class)
@Import(ConfiguracionSeguridad.class)
@TestPropertySource(properties = "tj.plataforma.oids=op-1")
class PlataformaEmpleadosControllerTest {

    private static final String CUERPO = """
            {"empresaId":10,"sucursalId":20,"rut":"12345678-5","nombres":"Ana","apellidos":"Soto","correo":"ana@nueva.cl"}""";

    @Autowired
    MockMvc mvc;
    @MockitoBean
    EmpleadoRepository repositorio;
    @MockitoBean
    ResolutorContexto resolutor;
    @MockitoBean
    JwtDecoder decoder;

    @Test
    @DisplayName("F02: el operador crea la ficha del administrador inicial con rol ADMINISTRADOR (201)")
    void operadorCrea() throws Exception {
        when(repositorio.save(any(Empleado.class))).thenAnswer(i -> i.getArgument(0));
        mvc.perform(post("/api/v1/plataforma/administradores").with(jwt().jwt(j -> j.claim("oid", "op-1")))
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("F02: una cuenta que no es operadora recibe 403 y no crea ficha")
    void noOperadorNoCrea() throws Exception {
        mvc.perform(post("/api/v1/plataforma/administradores").with(jwt().jwt(j -> j.claim("oid", "otro")))
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isForbidden());
        verify(repositorio, never()).save(any());
    }
}
