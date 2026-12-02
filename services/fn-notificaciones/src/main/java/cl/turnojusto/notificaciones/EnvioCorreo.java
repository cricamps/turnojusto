package cl.turnojusto.notificaciones;

/** Puerto de salida para enviar un correo. */
public interface EnvioCorreo {

    /** Envía el correo o lanza una excepción (Service Bus reintenta el mensaje). */
    void enviar(Correo correo);
}
