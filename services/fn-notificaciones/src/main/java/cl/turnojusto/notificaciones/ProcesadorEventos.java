package cl.turnojusto.notificaciones;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.function.Consumer;

/**
 * Lógica de la función, sin dependencias del runtime de Azure Functions para poder probarla:
 * lee el sobre del evento, descarta los repetidos, redacta los correos y los envía.
 */
public class ProcesadorEventos {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final RegistroProcesados registro;
    private final EnvioCorreo envio;
    private final Redactor redactor;
    private final String redirigirA;

    /**
     * @param redirigirA si no es vacío (ambiente QA), todos los correos van a ese buzón con el
     *                   destinatario original indicado en el asunto y en el cuerpo
     */
    public ProcesadorEventos(RegistroProcesados registro, EnvioCorreo envio, Redactor redactor, String redirigirA) {
        this.registro = registro;
        this.envio = envio;
        this.redactor = redactor;
        this.redirigirA = redirigirA == null ? "" : redirigirA.trim();
    }

    /** Resultado de procesar un mensaje, para el log de la función. */
    public record Resultado(String eventoId, String tipoEvento, boolean duplicado, int correos) {
    }

    public Resultado procesar(String mensaje, Consumer<String> log) {
        JsonNode sobre;
        try {
            sobre = JSON.readTree(mensaje);
        } catch (Exception e) {
            throw new IllegalArgumentException("El mensaje no es un JSON válido", e);
        }
        String eventoId = sobre.path("eventoId").asText("");
        String tipo = sobre.path("tipoEvento").asText("");
        if (eventoId.isBlank() || tipo.isBlank()) {
            throw new IllegalArgumentException("El mensaje no trae eventoId ni tipoEvento");
        }
        if (registro.yaProcesado(eventoId)) {
            log.accept("Evento " + tipo + " " + eventoId + " ya procesado: se descarta la copia");
            return new Resultado(eventoId, tipo, true, 0);
        }
        String diagDatos = sobre.path("datos").toString();
        log.accept("DIAG datos " + tipo + " " + eventoId + " tipoNodo=" + sobre.path("datos").getNodeType()
                + " largo=" + diagDatos.length() + ": " + diagDatos.substring(0, Math.min(400, diagDatos.length())));
        List<Correo> correos = redactor.redactar(tipo, sobre.path("datos"));
        for (Correo c : correos) {
            Correo envioReal = redirigirA.isEmpty() ? c : c.redirigidoA(redirigirA);
            envio.enviar(envioReal);
            log.accept("Correo «" + c.asunto() + "» enviado a " + envioReal.para());
        }
        registro.marcarProcesado(eventoId, tipo, correos.size());
        log.accept("Evento " + tipo + " " + eventoId + " procesado: " + correos.size() + " correo(s)");
        return new Resultado(eventoId, tipo, false, correos.size());
    }
}
