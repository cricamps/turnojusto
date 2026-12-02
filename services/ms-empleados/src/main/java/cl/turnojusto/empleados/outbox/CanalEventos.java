package cl.turnojusto.empleados.outbox;

/**
 * Destino al que el publicador del outbox entrega cada evento. En QA y producción es un tópico
 * de Azure Service Bus ({@link CanalServiceBus}); sin conexión configurada (desarrollo y pruebas)
 * el evento solo queda en el log ({@link CanalLog}).
 */
public interface CanalEventos {

    /** Entrega el evento o lanza una excepción; el publicador reintenta hasta 5 veces. */
    void enviar(OutboxEvento evento);

    /** Nombre del destino, para el log y el endpoint de salud. */
    String destino();
}
