package cl.turnojusto.asignacion.integracion;

import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Adaptador REST de {@link FuentesAsignacion} hacia ms-organizacion, ms-empleados y ms-turnos. */
@Component
public class FuentesAsignacionRest implements FuentesAsignacion {

    private final ClienteServicio organizacion;
    private final ClienteServicio empleados;
    private final ClienteServicio turnos;

    @Autowired
    public FuentesAsignacionRest(RestClient.Builder builder,
                                 @Value("${tj.organizacion.url:http://localhost:8081}") String urlOrganizacion,
                                 @Value("${tj.empleados.url:http://localhost:8082}") String urlEmpleados,
                                 @Value("${tj.turnos.url:http://localhost:8083}") String urlTurnos) {
        this(ClienteServicio.conTimeouts(builder), urlOrganizacion, urlEmpleados, urlTurnos, true);
    }

    /** Para pruebas: usa el builder tal cual (permite enlazar MockRestServiceServer). */
    FuentesAsignacionRest(RestClient.Builder builder, String urlOrganizacion, String urlEmpleados, String urlTurnos,
                          boolean sinTimeouts) {
        this.organizacion = new ClienteServicio("ms-organizacion", builder, urlOrganizacion);
        this.empleados = new ClienteServicio("ms-empleados", builder, urlEmpleados);
        this.turnos = new ClienteServicio("ms-turnos", builder, urlTurnos);
    }

    @Override
    public Equipo equipo(Long equipoId) {
        return organizacion.leer(c -> c.get().uri("/api/v1/equipos/{id}", equipoId)
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .retrieve().body(Equipo.class), "El equipo no existe");
    }

    @Override
    public List<Feriado> feriados(Long sucursalId, LocalDate desde, LocalDate hasta) {
        return organizacion.leer(c -> c.get()
                .uri(u -> u.path("/api/v1/feriados").queryParam("sucursalId", sucursalId)
                        .queryParam("desde", desde).queryParam("hasta", hasta).build())
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .retrieve().body(new ParameterizedTypeReference<List<Feriado>>() { }), "La sucursal no existe");
    }

    @Override
    public List<Integrante> integrantes(Long equipoId) {
        PaginaIntegrantes p = empleados.leer(c -> c.get()
                .uri(u -> u.path("/api/v1/empleados").queryParam("equipoId", equipoId)
                        .queryParam("tamano", 100).build())
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .retrieve().body(PaginaIntegrantes.class), "El equipo no existe");
        return p == null ? List.of() : p.contenido();
    }

    @Override
    public List<Restriccion> restricciones(Long equipoId, LocalDate desde, LocalDate hasta) {
        return empleados.leer(c -> c.get()
                .uri(u -> u.path("/api/v1/empleados/disponibilidad").queryParam("equipoId", equipoId)
                        .queryParam("desde", desde).queryParam("hasta", hasta).build())
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .retrieve().body(new ParameterizedTypeReference<List<Restriccion>>() { }), "El equipo no existe");
    }

    @Override
    public List<ConfigTurno> turnos(Long equipoId) {
        return turnos.leer(c -> c.get()
                .uri(u -> u.path("/api/v1/turnos/config").queryParam("equipoId", equipoId).build())
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .retrieve().body(new ParameterizedTypeReference<List<ConfigTurno>>() { }), "El equipo no existe");
    }

    @Override
    public CalendarioPublicado publicar(SolicitudPublicacion solicitud) {
        return turnos.escribir(c -> c.post().uri("/api/v1/calendarios")
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .contentType(MediaType.APPLICATION_JSON).body(solicitud)
                .retrieve().body(CalendarioPublicado.class), "El equipo no existe");
    }

    /** Página de ms-empleados (solo el contenido interesa). */
    record PaginaIntegrantes(List<Integrante> contenido, long total) {
    }
}
