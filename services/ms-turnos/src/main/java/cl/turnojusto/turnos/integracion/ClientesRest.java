package cl.turnojusto.turnos.integracion;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Adaptadores REST hacia ms-organizacion y ms-empleados con reenvío del token del usuario. */
@Component
public class ClientesRest implements ConsultaOrganizacion, ConsultaEmpleados {

    private final ClienteServicio organizacion;
    private final ClienteServicio empleados;

    @Autowired
    public ClientesRest(RestClient.Builder builder,
                        @Value("${tj.organizacion.url:http://localhost:8081}") String urlOrganizacion,
                        @Value("${tj.empleados.url:http://localhost:8082}") String urlEmpleados) {
        this(urlOrganizacion, urlEmpleados, ClienteServicio.conTimeouts(builder));
    }

    /** Para pruebas: usa el builder tal cual (permite enlazar MockRestServiceServer). */
    ClientesRest(String urlOrganizacion, String urlEmpleados, RestClient.Builder builder) {
        this.organizacion = new ClienteServicio("ms-organizacion", builder, urlOrganizacion);
        this.empleados = new ClienteServicio("ms-empleados", builder, urlEmpleados);
    }

    @Override
    public Equipo equipo(Long equipoId) {
        return organizacion.leer(c -> c.get().uri("/api/v1/equipos/{id}", equipoId)
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .retrieve().body(Equipo.class), "El equipo no existe");
    }

    @Override
    public Sucursal sucursal(Long sucursalId) {
        return organizacion.leer(c -> c.get().uri("/api/v1/sucursales/{id}", sucursalId)
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .retrieve().body(Sucursal.class), "La sucursal no existe");
    }

    @Override
    public Set<Long> integrantes(Long equipoId) {
        Pagina p = empleados.leer(c -> c.get()
                .uri(u -> u.path("/api/v1/empleados").queryParam("equipoId", equipoId).queryParam("tamano", 100).build())
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .retrieve().body(Pagina.class), "El equipo no existe");
        Set<Long> ids = new HashSet<>();
        if (p != null) {
            p.contenido().forEach(e -> ids.add(e.id()));
        }
        return ids;
    }

    @Override
    public List<Persona> directorio() {
        Persona[] personas = empleados.leer(c -> c.get().uri("/api/v1/empleados/directorio")
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .retrieve().body(Persona[].class), "No se pudo leer el directorio");
        return personas == null ? List.of() : List.of(personas);
    }

    @Override
    public List<Contacto> contactos(Collection<Long> ids, Collection<Long> coordinadoresDeSucursales) {
        Contacto[] contactos = empleados.leer(c -> c.post().uri("/api/v1/empleados/contactos")
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .body(new SolicitudContactos(List.copyOf(ids), List.copyOf(coordinadoresDeSucursales)))
                .retrieve().body(Contacto[].class), "No se pudieron leer los contactos");
        return contactos == null ? List.of() : List.of(contactos);
    }

    @Override
    public Set<Long> noDisponibles(LocalDate fecha) {
        NoDisponibles r = empleados.leer(c -> c.get()
                .uri(u -> u.path("/api/v1/empleados/disponibilidad/no-disponibles").queryParam("fecha", fecha).build())
                .header(ClienteServicio.AUTORIZACION, ClienteServicio.bearer())
                .retrieve().body(NoDisponibles.class), "No se pudo leer la disponibilidad");
        return r == null || r.empleadoIds() == null ? Set.of() : Set.copyOf(r.empleadoIds());
    }

    record NoDisponibles(LocalDate fecha, List<Long> empleadoIds) {
    }

    record SolicitudContactos(List<Long> ids, List<Long> coordinadoresDeSucursales) {
    }

    record Pagina(List<Ficha> contenido) {
    }

    record Ficha(Long id) {
    }
}
