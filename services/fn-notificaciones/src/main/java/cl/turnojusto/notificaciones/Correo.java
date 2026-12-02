package cl.turnojusto.notificaciones;

/** Un correo listo para enviar. */
public record Correo(String para, String nombrePara, String asunto, String html, String texto) {

    /** Copia del correo dirigida a otro buzón (ambiente QA), con el destinatario original a la vista. */
    public Correo redirigidoA(String buzon) {
        String aviso = "[QA] Destinatario original: " + nombrePara + " <" + para + ">";
        return new Correo(buzon, nombrePara, "[QA → " + para + "] " + asunto,
                "<p style=\"background:#FFF4CE;padding:8px 12px;border-radius:6px;font-family:Segoe UI,Arial,sans-serif;"
                        + "font-size:13px\">" + Redactor.escapar(aviso) + "</p>" + html,
                aviso + "\n\n" + texto);
    }
}
