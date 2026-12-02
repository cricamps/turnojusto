package cl.turnojusto.notificaciones;

/**
 * Registro de eventos ya procesados: hace que el consumo sea idempotente (CP-16). Service Bus
 * entrega cada mensaje al menos una vez y el outbox puede reenviar un evento después de un fallo;
 * el identificador del evento permite descartar las copias sin enviar correos repetidos.
 */
public interface RegistroProcesados {

    boolean yaProcesado(String eventoId);

    void marcarProcesado(String eventoId, String tipoEvento, int correos);
}
