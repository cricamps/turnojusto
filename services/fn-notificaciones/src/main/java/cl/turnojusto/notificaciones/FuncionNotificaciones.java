package cl.turnojusto.notificaciones;

import com.microsoft.azure.functions.ExecutionContext;
import com.microsoft.azure.functions.annotation.FunctionName;
import com.microsoft.azure.functions.annotation.ServiceBusTopicTrigger;

/**
 * fn-notificaciones: avisos por correo de TurnoJusto (F11).
 *
 * <p>Está suscrita (suscripción {@code fn-notificaciones}) a los tópicos donde publican sus
 * eventos ms-turnos y ms-empleados. Cada evento trae los destinatarios, así la función no consulta
 * a otros servicios. Si el envío falla, la excepción devuelve el mensaje a Service Bus, que lo
 * reintenta y después de 10 intentos lo deja en la cola de mensajes muertos.</p>
 *
 * <p>Configuración (Application settings): {@code TJ_SERVICEBUS} (conexión de escucha),
 * {@code TJ_ACS_CONEXION}, {@code TJ_CORREO_REMITENTE}, {@code TJ_URL_APLICACION} y, solo en QA,
 * {@code TJ_CORREO_REDIRIGIR_A}.</p>
 */
public class FuncionNotificaciones {

    private static volatile ProcesadorEventos procesador;

    @FunctionName("eventosTurnos")
    public void eventosTurnos(
            @ServiceBusTopicTrigger(name = "mensaje", topicName = "eventos-turnos",
                    subscriptionName = "fn-notificaciones", connection = "TJ_SERVICEBUS") String mensaje,
            final ExecutionContext contexto) {
        procesar(mensaje, contexto);
    }

    @FunctionName("eventosEmpleados")
    public void eventosEmpleados(
            @ServiceBusTopicTrigger(name = "mensaje", topicName = "eventos-empleados",
                    subscriptionName = "fn-notificaciones", connection = "TJ_SERVICEBUS") String mensaje,
            final ExecutionContext contexto) {
        procesar(mensaje, contexto);
    }

    private static void procesar(String mensaje, ExecutionContext contexto) {
        ProcesadorEventos.Resultado r = procesador().procesar(mensaje, linea -> contexto.getLogger().info(linea));
        contexto.getLogger().info("Resultado: " + r);
    }

    private static ProcesadorEventos procesador() {
        if (procesador == null) {
            synchronized (FuncionNotificaciones.class) {
                if (procesador == null) {
                    procesador = new ProcesadorEventos(
                            new TablaProcesados(requerida("AzureWebJobsStorage")),
                            new EnvioAcs(requerida("TJ_ACS_CONEXION"), requerida("TJ_CORREO_REMITENTE")),
                            new Redactor(System.getenv().getOrDefault("TJ_URL_APLICACION", "https://turnojusto.xkcx.cl")),
                            System.getenv("TJ_CORREO_REDIRIGIR_A"));
                }
            }
        }
        return procesador;
    }

    private static String requerida(String nombre) {
        String valor = System.getenv(nombre);
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException("Falta la configuración " + nombre + " en la Function App");
        }
        return valor;
    }
}
