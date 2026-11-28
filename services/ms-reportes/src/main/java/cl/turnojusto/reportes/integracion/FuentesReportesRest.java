package cl.turnojusto.reportes.integracion;

import java.time.YearMonth;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Adaptador REST de {@link FuentesReportes} (reenvía el token del usuario, timeouts de 3 s y 10 s). */
@Component
public class FuentesReportesRest implements FuentesReportes {

    private final ClienteServicio organizacion;
    private final ClienteServicio empleados;
    private final ClienteServicio turnos;
    private final ClienteServicio asignacion;

    @Autowired
    public FuentesReportesRest(RestClient.Builder builder,
                               @Value("${tj.organizacion.url:http://localhost:8081}") String urlOrganizacion,
                               @Value("${tj.empleados.url:http://localhost:8082}") String urlEmpleados,
                               @Value("${tj.turnos.url:http://localhost:8083}") String urlTurnos,
                               @Value("${tj.asignacion.url:http://localhost:8084}") String urlAsignacion) {
        this(ClienteServicio.conTimeouts(builder), urlOrganizacion, urlEmpleados, urlTurnos, urlAsignacion, true);
    }

    /** Para pruebas: usa el builder tal cual (permite enlazar MockRestServiceServer). */
    FuentesReportesRest(RestClient.Builder builder, String urlOrganizacion, String urlEmpleados, String urlTurnos,
                        String urlAsignacion, boolean sinTimeouts) {
        this.organizacion = new ClienteServicio("ms-organizacion", builder, urlOrganizacion);
        this.empleados = new ClienteServicio("ms-empleados", builder, urlEmpleados);
        this.turnos = new ClienteServicio("ms-turnos", builder, urlTurnos);
        this.asignacion = new ClienteServicio("ms-asignacion", builder, urlAsignacion);
    }

    @Override
    public List<TurnoPublicado> turnosPublicados(YearMonth desde, YearMonth hasta) {
        return lista(turnos.leer(c -> c.get()
                .uri(u -> u.path("/api/v1/calendarios/publicados").queryParam("desde", desde)
                        .queryParam("hasta", hasta).build())
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .retrieve().body(new ParameterizedTypeReference<List<TurnoPublicado>>() { }), "Sin calendarios"));
    }

    @Override
    public List<ReemplazoAprobado> reemplazosAprobados(YearMonth desde, YearMonth hasta) {
        return lista(turnos.leer(c -> c.get()
                .uri(u -> u.path("/api/v1/reemplazos/aprobados").queryParam("desde", desde)
                        .queryParam("hasta", hasta).build())
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .retrieve().body(new ParameterizedTypeReference<List<ReemplazoAprobado>>() { }), "Sin reemplazos"));
    }

    @Override
    public List<Cuota> cuotas(Long propuestaId) {
        Propuesta p = asignacion.leer(c -> c.get().uri("/api/v1/propuestas/{id}", propuestaId)
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .retrieve().body(Propuesta.class), "La propuesta no existe");
        return p == null || p.cuotas() == null ? List.of() : p.cuotas();
    }

    @Override
    public List<Persona> directorio() {
        return lista(empleados.leer(c -> c.get().uri("/api/v1/empleados/directorio")
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .retrieve().body(new ParameterizedTypeReference<List<Persona>>() { }), "Sin directorio"));
    }

    @Override
    public List<Sucursal> sucursales() {
        return lista(organizacion.leer(c -> c.get().uri("/api/v1/sucursales")
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .retrieve().body(new ParameterizedTypeReference<List<Sucursal>>() { }), "Sin sucursales"));
    }

    @Override
    public List<Equipo> equipos() {
        return lista(organizacion.leer(c -> c.get().uri("/api/v1/equipos")
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .retrieve().body(new ParameterizedTypeReference<List<Equipo>>() { }), "Sin equipos"));
    }

    private static <T> List<T> lista(List<T> l) {
        return l == null ? List.of() : l;
    }

    /** Solo las cuotas de la respuesta de ms-asignacion. */
    record Propuesta(Long id, List<Cuota> cuotas) {
    }
}
