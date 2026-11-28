package cl.turnojusto.reportes.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Contratos que ms-reportes espera de ms-turnos, ms-asignacion, ms-empleados y ms-organizacion. */
class FuentesReportesRestTest {

    private MockRestServiceServer servidor;
    private FuentesReportesRest fuentes;

    @BeforeEach
    void preparar() {
        Jwt jwt = Jwt.withTokenValue("tk").header("alg", "none").claim("oid", "x")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
        RestClient.Builder builder = RestClient.builder();
        servidor = MockRestServiceServer.bindTo(builder).ignoreExpectOrder(true).build();
        fuentes = new FuentesReportesRest(builder, "http://org", "http://emp", "http://tur", "http://asg", true);
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Lee turnos publicados, reemplazos, cuotas, directorio, sucursales y equipos con el token del usuario")
    void lecturas() {
        servidor.expect(once(), requestTo("http://tur/api/v1/calendarios/publicados?desde=2026-11&hasta=2026-12"))
                .andExpect(header("Authorization", "Bearer tk"))
                .andRespond(withSuccess("""
                        [{"asignacionId":7,"calendarioId":900,"propuestaId":77,"equipoId":2001,"sucursalId":1001,
                        "fecha":"2026-12-04","configTurnoId":5001,"empleadoId":3002,"cubiertoPor":3003,
                        "estado":"REEMPLAZADO","esExcepcion":false}]""", MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo("http://tur/api/v1/reemplazos/aprobados?desde=2026-11&hasta=2026-12"))
                .andRespond(withSuccess("""
                        [{"asignacionId":7,"solicitanteId":3002,"reemplazanteId":3003,"tipo":"INTERNO",
                        "sucursalId":1001,"sucursalReemplazanteId":1001}]""", MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo("http://asg/api/v1/propuestas/77"))
                .andRespond(withSuccess("""
                        {"id":77,"estado":"PUBLICADA","cuotas":[{"empleadoId":3002,"capacidad":6,"cuotaEsperada":2.67,
                        "asignados":3,"deficitPrevio":0,"desviacion":0.33}]}""", MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo("http://emp/api/v1/empleados/directorio"))
                .andRespond(withSuccess("[{\"id\":3002,\"nombre\":\"Valentina Rojas\",\"sucursalId\":1001,\"equipoId\":2001,\"rol\":\"EMPLEADO\"}]",
                        MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo("http://org/api/v1/sucursales"))
                .andRespond(withSuccess("[{\"id\":1001,\"nombre\":\"Casa Matriz\",\"codigo\":\"CEN\"}]", MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo("http://org/api/v1/equipos"))
                .andRespond(withSuccess("[{\"id\":2001,\"sucursalId\":1001,\"nombre\":\"Cajas\"}]", MediaType.APPLICATION_JSON));

        YearMonth nov = YearMonth.of(2026, 11);
        YearMonth dic = YearMonth.of(2026, 12);
        assertThat(fuentes.turnosPublicados(nov, dic)).singleElement()
                .extracting(FuentesReportes.TurnoPublicado::cubiertoPor).isEqualTo(3003L);
        assertThat(fuentes.reemplazosAprobados(nov, dic)).singleElement()
                .extracting(FuentesReportes.ReemplazoAprobado::tipo).isEqualTo("INTERNO");
        assertThat(fuentes.cuotas(77L)).singleElement()
                .extracting(FuentesReportes.Cuota::cuotaEsperada).isEqualTo(2.67);
        assertThat(fuentes.directorio()).singleElement().extracting(FuentesReportes.Persona::nombre)
                .isEqualTo("Valentina Rojas");
        assertThat(fuentes.sucursales()).singleElement().extracting(FuentesReportes.Sucursal::nombre)
                .isEqualTo("Casa Matriz");
        assertThat(fuentes.equipos()).singleElement().extracting(FuentesReportes.Equipo::nombre).isEqualTo("Cajas");
        servidor.verify();
    }

    @Test
    @DisplayName("Si ms-turnos falla dos veces responde 503 (servicio no disponible)")
    void servicioCaido() {
        servidor.expect(times(2), requestTo("http://tur/api/v1/calendarios/publicados?desde=2026-12&hasta=2026-12"))
                .andRespond(withServerError());
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> fuentes.turnosPublicados(YearMonth.of(2026, 12), YearMonth.of(2026, 12)))
                .isInstanceOf(ClienteServicio.ServicioNoDisponible.class);
    }
}
