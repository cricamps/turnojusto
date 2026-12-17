package cl.turnojusto.organizacion.empresa;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.turnojusto.organizacion.comun.ManejadorErrores;
import cl.turnojusto.organizacion.seguridad.ConfiguracionSeguridad;
import cl.turnojusto.organizacion.seguridad.ContextoUsuario;
import cl.turnojusto.organizacion.seguridad.ResolutorContexto;
import cl.turnojusto.organizacion.seguridad.Rol;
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

@WebMvcTest(EmpresaController.class)
@Import({ConfiguracionSeguridad.class, ManejadorErrores.class})
class EmpresaControllerTest {

    private static final String CUERPO = """
            {"razonSocial":"  Comercial Demo SpA ","nombreFantasia":"","correoContacto":"CONTACTO@Demo.cl","telefono":"+56 2 2345 6789"}""";

    @Autowired
    MockMvc mvc;
    @MockitoBean
    EmpresaRepository repositorio;
    @MockitoBean
    ResolutorContexto resolutor;
    @MockitoBean
    JwtDecoder decoder;

    private void comoRol(Rol rol) {
        when(resolutor.resolver(any())).thenReturn(Optional.of(
                new ContextoUsuario("oid", 1L, 1000L, 1001L, null, rol, "Usuario", "u@x.cl")));
    }

    @Test
    @DisplayName("Cualquier rol ve los datos de su empresa")
    void obtiene() throws Exception {
        comoRol(Rol.EMPLEADO);
        when(repositorio.findById(1000L)).thenReturn(Optional.of(new Empresa("76123456-0", "Comercial Demo SpA", "c@demo.cl")));
        mvc.perform(get("/api/v1/empresa").with(jwt()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.razonSocial").value("Comercial Demo SpA"));
    }

    @Test
    @DisplayName("El Administrador edita la empresa: limpia espacios y normaliza el correo")
    void actualiza() throws Exception {
        comoRol(Rol.ADMINISTRADOR);
        when(repositorio.findById(1000L)).thenReturn(Optional.of(new Empresa("76123456-0", "Antigua", "a@demo.cl")));
        when(repositorio.save(any(Empresa.class))).thenAnswer(i -> i.getArgument(0));
        mvc.perform(put("/api/v1/empresa").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.razonSocial").value("Comercial Demo SpA"))
                .andExpect(jsonPath("$.correoContacto").value("contacto@demo.cl"))
                .andExpect(jsonPath("$.nombreFantasia").doesNotExist());
    }

    @Test
    @DisplayName("F02: el Administrador crea una empresa nueva (201) con RUT normalizado")
    void creaEmpresa() throws Exception {
        comoRol(Rol.ADMINISTRADOR);
        when(repositorio.save(any(Empresa.class))).thenAnswer(i -> i.getArgument(0));
        mvc.perform(post("/api/v1/empresa").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rut\":\"76123456-k\",\"razonSocial\":\"Nueva SpA\",\"correoContacto\":\"CONTACTO@Nueva.cl\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rut").value("76123456-K"))
                .andExpect(jsonPath("$.correoContacto").value("contacto@nueva.cl"));
    }

    @Test
    @DisplayName("F02: el Coordinador no crea empresas (403)")
    void coordinadorNoCrea() throws Exception {
        comoRol(Rol.COORDINADOR);
        mvc.perform(post("/api/v1/empresa").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rut\":\"76123456-K\",\"razonSocial\":\"X\",\"correoContacto\":\"a@b.cl\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("CP-34: el Coordinador no edita la empresa (403)")
    void coordinadorNoEdita() throws Exception {
        comoRol(Rol.COORDINADOR);
        mvc.perform(put("/api/v1/empresa").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Un correo inválido responde 400 y una empresa inexistente 404")
    void validaciones() throws Exception {
        comoRol(Rol.ADMINISTRADOR);
        mvc.perform(put("/api/v1/empresa").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO.replace("CONTACTO@Demo.cl", "no-es-correo")))
                .andExpect(status().isBadRequest());
        when(repositorio.findById(eq(1000L))).thenReturn(Optional.empty());
        mvc.perform(get("/api/v1/empresa").with(jwt())).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CP-01: sin token no se accede a la empresa")
    void sinToken() throws Exception {
        mvc.perform(get("/api/v1/empresa")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/empresa")).andExpect(status().isUnauthorized());
    }
}
