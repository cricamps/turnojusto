package cl.turnojusto.asignacion.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import cl.turnojusto.asignacion.integracion.FuentesAsignacion.AsignacionPublicada;
import cl.turnojusto.asignacion.integracion.FuentesAsignacion.SolicitudPublicacion;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Contratos que ms-asignacion espera de ms-organizacion, ms-empleados y ms-turnos. */
class FuentesAsignacionRestTest {

    private static final LocalDate D1 = LocalDate.of(2026, 12, 1);
    private static final LocalDate D31 = LocalDate.of(2026, 12, 31);

    private MockRestServiceServer servidor;
    private FuentesAsignacionRest fuentes;

    @BeforeEach
    void preparar() {
        Jwt jwt = Jwt.withTokenValue("tk").header("alg", "none").claim("oid", "x")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
        RestClient.Builder builder = RestClient.builder();
        servidor = MockRestServiceServer.bindTo(builder).ignoreExpectOrder(true).build();
        fuentes = new FuentesAsignacionRest(builder, "http://org", "http://emp", "http://tur", true);
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Lee feriados, integrantes, restricciones y turnos con el token del usuario")
    void lecturas() {
        servidor.expect(once(), requestTo("http://org/api/v1/feriados?sucursalId=1001&desde=2026-12-01&hasta=2026-12-31"))
                .andExpect(header("Authorization", "Bearer tk"))
                .andRespond(withSuccess("[{\"fecha\":\"2026-12-25\",\"nombre\":\"Navidad\",\"alcance\":\"NACIONAL\"}]",
                        MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo("http://emp/api/v1/empleados?equipoId=2001&tamano=100"))
                .andRespond(withSuccess("""
                        {"contenido":[{"id":3001,"nombres":"Carlos","apellidos":"Soto","fechaIngresoRotacion":"2026-01-05",
                        "estado":"ACTIVO","equipoId":2001}],"total":1}""", MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo("http://emp/api/v1/empleados/disponibilidad?equipoId=2001&desde=2026-12-01&hasta=2026-12-31"))
                .andRespond(withSuccess("[{\"empleadoId\":3003,\"fechaDesde\":\"2026-12-04\",\"fechaHasta\":\"2026-12-04\",\"tipo\":\"NO_PUEDE\"}]",
                        MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo("http://tur/api/v1/turnos/config?equipoId=2001"))
                .andRespond(withSuccess("""
                        [{"id":5001,"nombre":"Viernes tarde","diaSemana":5,"horaInicio":"17:00","horaFin":"21:00",
                        "personasRequeridas":2,"vigenteDesde":"2026-11-01","vigenteHasta":null,"activo":true}]""",
                        MediaType.APPLICATION_JSON));

        assertThat(fuentes.feriados(1001L, D1, D31)).singleElement().extracting(FuentesAsignacion.Feriado::nombre)
                .isEqualTo("Navidad");
        assertThat(fuentes.integrantes(2001L)).singleElement().extracting(FuentesAsignacion.Integrante::id)
                .isEqualTo(3001L);
        assertThat(fuentes.restricciones(2001L, D1, D31)).singleElement()
                .extracting(FuentesAsignacion.Restriccion::empleadoId).isEqualTo(3003L);
        assertThat(fuentes.turnos(2001L)).singleElement().extracting(FuentesAsignacion.ConfigTurno::personasRequeridas)
                .isEqualTo(2);
        servidor.verify();
    }

    @Test
    @DisplayName("Publica en ms-turnos y lee el calendario creado")
    void publicar() {
        servidor.expect(once(), requestTo("http://tur/api/v1/calendarios")).andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"id\":900,\"version\":1}", MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo("http://org/api/v1/equipos/2001"))
                .andRespond(withSuccess("{\"id\":2001,\"sucursalId\":1001,\"nombre\":\"Cajas\",\"estado\":\"ACTIVO\"}",
                        MediaType.APPLICATION_JSON));

        var r = fuentes.publicar(new SolicitudPublicacion(2001L, 2026, 12, 77L, List.of(
                new AsignacionPublicada(5001L, LocalDate.of(2026, 12, 4), 3001L, false, null, null))));
        assertThat(r.version()).isEqualTo(1);
        assertThat(fuentes.equipo(2001L).sucursalId()).isEqualTo(1001L);
    }
}
