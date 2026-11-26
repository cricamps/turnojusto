package cl.turnojusto.asignacion.integracion;

import cl.turnojusto.asignacion.comun.RecursoNoEncontradoException;
import cl.turnojusto.asignacion.comun.ReglaNegocioException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * Llamadas REST a otro microservicio dentro de la VPC (por el ALB interno) con:
 * <ul>
 *   <li><b>token relay</b>: se reenvía el token del usuario, así cada servicio aplica sus
 *       propias reglas de empresa, sucursal y rol;</li>
 *   <li><b>timeouts</b> de conexión (3 s) y de lectura (10 s);</li>
 *   <li><b>un reintento</b> en las lecturas cuando el servicio no responde o devuelve 5xx.</li>
 * </ul>
 * Los errores se traducen a mensajes en español para el usuario.
 */
public class ClienteServicio {

    private static final Logger LOG = LoggerFactory.getLogger(ClienteServicio.class);

    private final String nombre;
    private final RestClient cliente;

    public ClienteServicio(String nombre, RestClient.Builder builder, String url) {
        this.nombre = nombre;
        this.cliente = builder.clone().baseUrl(url).build();
    }

    /** Copia del builder con los timeouts de conexión (3 s) y lectura (10 s). */
    public static RestClient.Builder conTimeouts(RestClient.Builder builder) {
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        fabrica.setReadTimeout(Duration.ofSeconds(10));
        return builder.clone().requestFactory(fabrica);
    }

    /** Lectura con un reintento ante fallas de red o 5xx. */
    public <T> T leer(Function<RestClient, T> llamada, String mensajeNoEncontrado) {
        try {
            return ejecutar(llamada, mensajeNoEncontrado);
        } catch (ServicioNoDisponible primera) {
            LOG.warn("{} no respondió; se reintenta una vez", nombre);
            return ejecutar(llamada, mensajeNoEncontrado);
        }
    }

    /** Escritura sin reintento (no es idempotente). */
    public <T> T escribir(Function<RestClient, T> llamada, String mensajeNoEncontrado) {
        return ejecutar(llamada, mensajeNoEncontrado);
    }

    private <T> T ejecutar(Function<RestClient, T> llamada, String mensajeNoEncontrado) {
        try {
            return llamada.apply(cliente);
        } catch (HttpClientErrorException.NotFound | HttpClientErrorException.Forbidden e) {
            throw new RecursoNoEncontradoException(mensajeNoEncontrado);
        } catch (HttpClientErrorException e) {
            throw new ReglaNegocioException(mensajeDe(e));
        } catch (HttpServerErrorException | ResourceAccessException e) {
            throw new ServicioNoDisponible(nombre + " no está disponible; intenta nuevamente en unos segundos");
        }
    }

    /** Usa el detalle RFC 9457 que devuelve el otro servicio, si viene. */
    private String mensajeDe(HttpClientErrorException e) {
        try {
            var problema = e.getResponseBodyAs(java.util.Map.class);
            if (problema != null && problema.get("detail") != null) {
                return problema.get("detail").toString();
            }
        } catch (RuntimeException ignorada) {
            // cuerpo no JSON
        }
        return nombre + " rechazó la solicitud (" + e.getStatusCode().value() + ")";
    }

    /** Encabezado Authorization con el token del usuario de la solicitud en curso. */
    public static String bearer() {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken t) {
            return "Bearer " + t.getToken().getTokenValue();
        }
        throw new IllegalStateException("No hay token para llamar a otro microservicio");
    }

    public static final String AUTORIZACION = HttpHeaders.AUTHORIZATION;

    /** El otro microservicio no respondió o falló (se responde 503). */
    public static class ServicioNoDisponible extends RuntimeException {
        public ServicioNoDisponible(String mensaje) {
            super(mensaje);
        }
    }
}
