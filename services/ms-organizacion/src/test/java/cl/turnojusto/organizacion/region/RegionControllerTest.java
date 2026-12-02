package cl.turnojusto.organizacion.region;

import static org.mockito.ArgumentMatchers.any;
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
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(RegionController.class)
@Import({ConfiguracionSeguridad.class, ManejadorErrores.class})
class RegionControllerTest {

    @Autowired
    MockMvc mvc;
    @MockitoBean
    RegionRepository repositorio;
    @MockitoBean
    ResolutorContexto resolutor;
    @MockitoBean
    JwtDecoder decoder;

    @Test
    @DisplayName("Lista las regiones de Chile de norte a sur")
    void lista() throws Exception {
        when(resolutor.resolver(any())).thenReturn(Optional.of(
                new ContextoUsuario("oid", 1L, 1000L, 1001L, null, Rol.ADMINISTRADOR, "Ana", "a@x.cl")));
        when(repositorio.findAllByOrderByOrdenAsc()).thenReturn(List.of(new Region("CL-AP", "Arica y Parinacota", 1),
                new Region("CL-RM", "Metropolitana de Santiago", 7)));
        mvc.perform(get("/api/v1/regiones").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].codigo").value("CL-AP"))
                .andExpect(jsonPath("$[1].nombre").value("Metropolitana de Santiago"));
        org.mockito.Mockito.verify(repositorio).findAllByOrderByOrdenAsc();
        mvc.perform(put("/api/v1/regiones").with(jwt())).andExpect(status().is4xxClientError());
        mvc.perform(post("/api/v1/regiones").with(jwt())).andExpect(status().is4xxClientError());
    }
}
