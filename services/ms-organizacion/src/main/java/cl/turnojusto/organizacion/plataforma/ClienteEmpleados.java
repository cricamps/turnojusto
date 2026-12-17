package cl.turnojusto.organizacion.plataforma;

import cl.turnojusto.organizacion.comun.ReglaNegocioException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/** Llama a ms-empleados para crear la ficha del administrador inicial de una empresa nueva. */
@Component
public class ClienteEmpleados {

    private final RestClient cliente;

    public ClienteEmpleados(RestClient.Builder builder, @Value("${tj.empleados.url:http://localhost:8081}") String url) {
        this.cliente = builder.baseUrl(url).build();
    }

    public void crearAdministrador(String tokenOperador, AdministradorInicial administrador) {
        try {
            cliente.post().uri("/api/v1/plataforma/administradores")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenOperador)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(administrador)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            throw new ReglaNegocioException("No se pudo crear el administrador inicial (" + e.getStatusCode() + ")");
        }
    }
}
