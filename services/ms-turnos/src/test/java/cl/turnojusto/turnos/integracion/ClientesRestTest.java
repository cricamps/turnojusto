package cl.turnojusto.turnos.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.twice;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import cl.turnojusto.turnos.comun.RecursoNoEncontradoException;
import cl.turnojusto.turnos.comun.ReglaNegocioException;
import cl.turnojusto.turnos.integracion.ClienteServicio.ServicioNoDisponible;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Token relay, reintento y traducción de errores hacia ms-organizacion y ms-empleados. */
class ClientesRestTest {

    private MockRestServiceServer servidor;
    private ClientesRest clientes;

    @BeforeEach
    void preparar() {
        Jwt jwt = Jwt.withTokenValue("tk-usuario").header("alg", "none").claim("oid", "x")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
        RestClient.Builder builder = RestClient.builder();
        servidor = MockRestServiceServer.bindTo(builder).ignoreExpectOrder(true).build();
        clientes = new ClientesRest("http://org", "http://emp", builder);
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Reenvía el token del usuario y lee el equipo")
    void equipo() {
        servidor.expect(once(), requestTo("http://org/api/v1/equipos/2001"))
                .andExpect(header("Authorization", "Bearer tk-usuario"))
                .andRespond(withSuccess("{\"id\":2001,\"sucursalId\":1001,\"nombre\":\"Cajas\",\"estado\":\"ACTIVO\"}",
                        MediaType.APPLICATION_JSON));
        assertThat(clientes.equipo(2001L).sucursalId()).isEqualTo(1001L);
    }

    @Test
    @DisplayName("CP-30: consulta a ms-empleados quiénes no pueden en la fecha, con el token del usuario")
    void noDisponibles() {
        servidor.expect(once(), requestTo("http://emp/api/v1/empleados/disponibilidad/no-disponibles?fecha=2026-12-04"))
                .andExpect(header("Authorization", "Bearer tk-usuario"))
                .andRespond(withSuccess("{\"fecha\":\"2026-12-04\",\"empleadoIds\":[3003,3010]}",
                        MediaType.APPLICATION_JSON));
        assertThat(clientes.noDisponibles(java.time.LocalDate.of(2026, 12, 4))).containsExactlyInAnyOrder(3003L, 3010L);
    }

    @Test
    @DisplayName("Un 404 o 403 del otro servicio se informa como 'no existe'")
    void noEncontrado() {
        servidor.expect(once(), requestTo("http://org/api/v1/sucursales/9")).andRespond(withStatus(HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> clientes.sucursal(9L)).isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("La sucursal no existe");
    }

    @Test
    @DisplayName("Un 422 del otro servicio conserva su mensaje")
    void reglaDelOtroServicio() {
        servidor.expect(once(), requestTo("http://org/api/v1/equipos/1"))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_CONTENT).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                        .body("{\"detail\":\"El equipo está inactivo\"}"));
        assertThatThrownBy(() -> clientes.equipo(1L)).isInstanceOf(ReglaNegocioException.class)
                .hasMessage("El equipo está inactivo");
    }

    @Test
    @DisplayName("Si el servicio falla, reintenta una vez y luego informa que no está disponible")
    void reintento() {
        servidor.expect(twice(), requestTo("http://emp/api/v1/empleados?equipoId=2001&tamano=100"))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY));
        assertThatThrownBy(() -> clientes.integrantes(2001L)).isInstanceOf(ServicioNoDisponible.class)
                .hasMessageContaining("ms-empleados");
        servidor.verify();
    }

    @Test
    @DisplayName("Obtiene los integrantes del equipo")
    void integrantes() {
        servidor.expect(once(), requestTo("http://emp/api/v1/empleados?equipoId=2001&tamano=100"))
                .andRespond(withSuccess("{\"contenido\":[{\"id\":3001},{\"id\":3002}],\"total\":2}",
                        MediaType.APPLICATION_JSON));
        assertThat(clientes.integrantes(2001L)).containsExactlyInAnyOrder(3001L, 3002L);
    }
}
