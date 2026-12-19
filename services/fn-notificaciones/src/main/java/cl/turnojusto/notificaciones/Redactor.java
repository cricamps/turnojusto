package cl.turnojusto.notificaciones;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Redacta los correos de cada tipo de evento según el motivo de cada destinatario. Es una clase
 * pura (sin red ni Azure), por eso concentra las pruebas de la función.
 */
public class Redactor {

    private static final Locale ES = Locale.forLanguageTag("es-CL");
    private static final DateTimeFormatter DMA = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final String urlAplicacion;

    public Redactor(String urlAplicacion) {
        this.urlAplicacion = urlAplicacion.endsWith("/") ? urlAplicacion.substring(0, urlAplicacion.length() - 1)
                : urlAplicacion;
    }

    /** Correos que corresponden al evento; lista vacía si el tipo no genera avisos. */
    public List<Correo> redactar(String tipoEvento, JsonNode datos) {
        List<Correo> correos = new ArrayList<>();
        for (JsonNode d : datos.path("destinatarios")) {
            String correo = d.path("correo").asText("");
            if (correo.isBlank()) {
                continue;
            }
            Mensaje m = mensaje(tipoEvento, d.path("motivo").asText(""), d, datos);
            if (m != null) {
                String nombre = d.path("nombre").asText("");
                correos.add(new Correo(correo, nombre, m.asunto, html(nombre, m), texto(nombre, m)));
            }
        }
        return correos;
    }

    /** Contenido de un aviso antes de darle formato. */
    record Mensaje(String asunto, List<String> parrafos, List<String[]> filas, String accion, String ruta) {
    }

    private Mensaje mensaje(String tipo, String motivo, JsonNode yo, JsonNode d) {
        return switch (tipo) {
            case "TurnoPublicado" -> "ASIGNADO".equals(motivo) ? publicado(yo, d) : null;
            case "ReemplazoSolicitado" -> solicitado(motivo, d);
            case "ReemplazoAprobacionParcial" -> "SOLICITANTE".equals(motivo) ? new Mensaje(
                    "Tu reemplazo del " + fecha(d) + " tiene una de las dos aprobaciones",
                    List.of("La solicitud para que " + nombre(d, "REEMPLAZANTE") + " cubra tu turno " + turno(d)
                            + " ya tiene una aprobación. Como es entre sucursales, falta la del otro coordinador.",
                            "Mientras tanto, el turno sigue a tu nombre."),
                    List.of(), "Ver mis reemplazos", "/reemplazos") : null;
            case "ReemplazoAprobado" -> aprobado(motivo, d);
            case "ReemplazoRechazado" -> rechazado(motivo, d);
            case "ReemplazoCancelado" -> "REEMPLAZANTE".equals(motivo) ? new Mensaje(
                    nombre(d, "SOLICITANTE") + " canceló la solicitud de reemplazo del " + fecha(d),
                    List.of(nombre(d, "SOLICITANTE") + " canceló la solicitud para que cubrieras su turno " + turno(d)
                            + ". No tienes que hacer nada."),
                    List.of(), "Ver mis turnos", "/mis-turnos") : null;
            case "ReemplazoVencido" -> "SOLICITANTE".equals(motivo) ? new Mensaje(
                    "Tu solicitud de reemplazo del " + fecha(d) + " venció",
                    List.of("El turno " + turno(d) + " empezó sin que se decidiera tu solicitud, así que quedó vencida "
                            + "y el turno siguió a tu nombre."),
                    List.of(), "Ver mis turnos", "/mis-turnos") : null;
            case "TurnoReasignado" -> "ASIGNADO".equals(motivo) ? new Mensaje(
                    "Se te asignó un turno el " + fecha(d),
                    List.of("Tu coordinador te asignó el turno " + turno(d) + ", que había quedado liberado. Ya aparece "
                            + "en tus turnos; si no puedes asistir, pide un reemplazo desde Mis turnos."),
                    List.of(), "Ver mis turnos", "/mis-turnos") : null;
            case "EmpleadoTrasladado" -> trasladado(motivo, d);
            case "EmpleadoRegistrado" -> "NUEVO".equals(motivo) ? new Mensaje(
                    "Tu cuenta de TurnoJusto ya está creada",
                    List.of("Tu coordinador te registró en TurnoJusto. Para ver tus turnos y el calendario de tu equipo, "
                            + "inicia sesión con tu correo corporativo de Microsoft.",
                            "Si no te llega la invitación de Microsoft, revisa la carpeta de spam o pídele a tu "
                                    + "coordinador que la reenvíe."),
                    List.of(), "Iniciar sesión", "/") : null;
            case "EmpleadoDesactivado" -> "COORDINADOR_ORIGEN".equals(motivo) ? new Mensaje(
                    d.path("nombre").asText("Una persona") + " dejó la rotación de tu sucursal",
                    List.of(d.path("nombre").asText("Una persona") + " quedó desactivada desde el "
                            + dia(d.path("fechaDesactivacion").asText()) + ". Sus turnos publicados desde esa fecha "
                            + "quedan liberados: revísalos en el calendario y asígnalos a otra persona del equipo."),
                    List.of(), "Abrir el calendario", "/calendario") : null;
            default -> null;
        };
    }

    private Mensaje publicado(JsonNode yo, JsonNode d) {
        long id = yo.path("empleadoId").asLong();
        List<String[]> filas = new ArrayList<>();
        for (JsonNode a : d.path("asignaciones")) {
            if (a.path("empleadoId").asLong() == id) {
                JsonNode t = d.path("turnos").path(a.path("configTurnoId").asText());
                filas.add(new String[] {dia(a.path("fecha").asText()), t.path("nombre").asText("Turno"),
                    t.path("horaInicio").asText("") + "–" + t.path("horaFin").asText("")});
            }
        }
        if (filas.isEmpty()) {
            return null;
        }
        String mes = mes(d.path("mes").asInt()) + " " + d.path("anio").asInt();
        String equipo = d.path("equipo").asText("tu equipo");
        int version = d.path("version").asInt(1);
        String asunto = version > 1 ? "Se actualizó tu calendario de " + mes + " · " + equipo
                : "Tus turnos de " + mes + " · " + equipo;
        String intro = version > 1
                ? "Tu coordinador publicó una nueva versión (" + version + ") del calendario de " + mes + " del equipo "
                        + equipo + ". Estos son tus turnos:"
                : "Se publicó el calendario de " + mes + " del equipo " + equipo + ". Tienes " + filas.size()
                        + (filas.size() == 1 ? " turno:" : " turnos:");
        return new Mensaje(asunto, List.of(intro, "Si no puedes asistir a alguno, pide un reemplazo desde Mis turnos."),
                filas, "Ver mis turnos", "/mis-turnos");
    }

    private Mensaje solicitado(String motivo, JsonNode d) {
        String solicitante = nombre(d, "SOLICITANTE");
        String reemplazante = nombre(d, "REEMPLAZANTE");
        String motivoSolicitud = d.path("motivoSolicitud").asText("");
        List<String[]> detalle = new ArrayList<>();
        detalle.add(new String[] {"Turno", turno(d)});
        detalle.add(new String[] {"Pide", solicitante});
        detalle.add(new String[] {"Cubriría", reemplazante});
        if (!motivoSolicitud.isBlank()) {
            detalle.add(new String[] {"Motivo", motivoSolicitud});
        }
        return switch (motivo) {
            case "SOLICITANTE" -> new Mensaje("Enviamos tu solicitud de reemplazo del " + fecha(d),
                    List.of("Pediste que " + reemplazante + " cubra tu turno " + turno(d) + ". Te avisaremos cuando "
                            + "el coordinador decida. Hasta entonces, el turno sigue a tu nombre."),
                    detalle, "Ver mis reemplazos", "/reemplazos");
            case "REEMPLAZANTE" -> new Mensaje(solicitante + " te pidió cubrir su turno del " + fecha(d),
                    List.of(solicitante + " pidió que cubras su turno " + turno(d) + ". El coordinador debe aprobarlo; "
                            + "te avisaremos si queda a tu nombre."),
                    detalle, "Ver la solicitud", "/reemplazos");
            case "COORDINADOR" -> new Mensaje("Reemplazo por decidir: " + solicitante + " → " + reemplazante,
                    List.of("Hay una solicitud de reemplazo en tu bandeja «Por decidir». Si el turno empieza sin una "
                            + "decisión, la solicitud vence sola."),
                    detalle, "Decidir ahora", "/reemplazos");
            case "COORDINADOR_REEMPLAZANTE" -> new Mensaje(
                    "Autoriza que " + reemplazante + " cubra un turno en otra sucursal",
                    List.of(reemplazante + ", de tu sucursal, cubriría un turno de otra sucursal. El reemplazo necesita "
                            + "tu autorización y la del coordinador de esa sucursal."),
                    detalle, "Decidir ahora", "/reemplazos");
            default -> null;
        };
    }

    private Mensaje aprobado(String motivo, JsonNode d) {
        return switch (motivo) {
            case "SOLICITANTE" -> new Mensaje(
                    "Reemplazo aprobado: " + nombre(d, "REEMPLAZANTE") + " cubrirá tu turno del " + fecha(d),
                    List.of("Se aprobó tu solicitud. El turno " + turno(d) + " ahora está a nombre de "
                            + nombre(d, "REEMPLAZANTE") + " y queda en el historial del calendario."),
                    List.of(), "Ver mis turnos", "/mis-turnos");
            case "REEMPLAZANTE" -> new Mensaje("Cubrirás el turno del " + fecha(d),
                    List.of("Se aprobó el reemplazo: cubrirás el turno " + turno(d) + " de " + nombre(d, "SOLICITANTE")
                            + ". Ya aparece en tus turnos."),
                    List.of(), "Ver mis turnos", "/mis-turnos");
            default -> null;
        };
    }

    private Mensaje rechazado(String motivo, JsonNode d) {
        String comentario = d.path("comentario").asText("");
        return switch (motivo) {
            case "SOLICITANTE" -> new Mensaje("Reemplazo rechazado: tu turno del " + fecha(d) + " sigue a tu nombre",
                    comentario.isBlank()
                            ? List.of("Se rechazó tu solicitud para que " + nombre(d, "REEMPLAZANTE") + " cubra tu turno "
                                    + turno(d) + ".")
                            : List.of("Se rechazó tu solicitud para que " + nombre(d, "REEMPLAZANTE") + " cubra tu turno "
                                    + turno(d) + ".", "Motivo del coordinador: " + comentario),
                    List.of(), "Ver mis turnos", "/mis-turnos");
            case "REEMPLAZANTE" -> new Mensaje("Ya no necesitas cubrir el turno del " + fecha(d),
                    List.of("Se rechazó la solicitud para que cubrieras el turno " + turno(d) + " de "
                            + nombre(d, "SOLICITANTE") + ". No tienes que hacer nada."),
                    List.of(), "Ver mis turnos", "/mis-turnos");
            default -> null;
        };
    }

    private Mensaje trasladado(String motivo, JsonNode d) {
        String nombre = d.path("nombre").asText("Una persona");
        String desde = dia(d.path("fechaEfectiva").asText());
        String destino = ubicacion(d);
        return switch (motivo) {
            case "TRASLADADO" -> new Mensaje("Tu traslado a " + destino,
                    List.of("Desde el " + desde + " perteneces a " + destino + ". Tus turnos futuros en tu equipo "
                            + "anterior quedan liberados y tu historial de turnos se conserva en los reportes."),
                    List.of(), "Ver mis turnos", "/mis-turnos");
            case "COORDINADOR_DESTINO" -> new Mensaje(nombre + " se incorpora a " + destino,
                    List.of(nombre + " fue trasladado a " + destino + " desde el " + desde + ". Considéralo al "
                            + "generar la próxima propuesta de turnos."),
                    List.of(), "Abrir el calendario", "/calendario");
            case "COORDINADOR_ORIGEN" -> new Mensaje(nombre + " deja tu sucursal",
                    List.of(nombre + " fue trasladado a " + destino + " desde el " + desde + ". Sus turnos publicados "
                            + "desde esa fecha quedan liberados: revísalos en el calendario y asígnalos a otra persona."),
                    List.of(), "Abrir el calendario", "/calendario");
            default -> null;
        };
    }

    // ------------------------------------------------------------------ formato

    private String html(String nombre, Mensaje m) {
        StringBuilder b = new StringBuilder();
        b.append("<div style=\"font-family:Segoe UI,Arial,sans-serif;max-width:560px;margin:0 auto;color:#1F2937\">")
                .append("<div style=\"background:#1565C0;color:#fff;padding:14px 20px;border-radius:8px 8px 0 0;")
                .append("font-size:18px;font-weight:600\">TurnoJusto</div>")
                .append("<div style=\"border:1px solid #E5E7EB;border-top:0;padding:20px;border-radius:0 0 8px 8px\">")
                .append("<p>Hola ").append(escapar(primerNombre(nombre))).append(":</p>");
        for (String p : m.parrafos) {
            b.append("<p style=\"line-height:1.5\">").append(escapar(p)).append("</p>");
        }
        if (!m.filas.isEmpty()) {
            b.append("<table style=\"border-collapse:collapse;width:100%;margin:8px 0 16px;font-size:14px\">");
            for (String[] fila : m.filas) {
                b.append("<tr>");
                for (int i = 0; i < fila.length; i++) {
                    b.append("<td style=\"border-bottom:1px solid #E5E7EB;padding:6px 8px;")
                            .append(i == 0 ? "font-weight:600" : "").append("\">").append(escapar(fila[i]))
                            .append("</td>");
                }
                b.append("</tr>");
            }
            b.append("</table>");
        }
        b.append("<p><a href=\"").append(escapar(urlAplicacion + m.ruta)).append("\" style=\"background:#1565C0;")
                .append("color:#fff;text-decoration:none;padding:10px 18px;border-radius:6px;display:inline-block\">")
                .append(escapar(m.accion)).append("</a></p>")
                .append("<p style=\"color:#6B7280;font-size:12px;margin-top:24px\">Este es un aviso automático de ")
                .append("TurnoJusto. No respondas este correo.</p></div></div>");
        return b.toString();
    }

    private String texto(String nombre, Mensaje m) {
        StringBuilder b = new StringBuilder("Hola ").append(primerNombre(nombre)).append(":\n\n");
        m.parrafos.forEach(p -> b.append(p).append("\n\n"));
        m.filas.forEach(f -> b.append("- ").append(String.join(" · ", f)).append('\n'));
        if (!m.filas.isEmpty()) {
            b.append('\n');
        }
        b.append(m.accion).append(": ").append(urlAplicacion).append(m.ruta)
                .append("\n\nEste es un aviso automático de TurnoJusto. No respondas este correo.");
        return b.toString();
    }

    static String escapar(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String primerNombre(String nombre) {
        String n = nombre == null ? "" : nombre.trim();
        return n.isEmpty() ? "" : n.split("\\s+")[0];
    }

    private static String nombre(JsonNode d, String motivo) {
        for (JsonNode x : d.path("destinatarios")) {
            if (motivo.equals(x.path("motivo").asText())) {
                return x.path("nombre").asText();
            }
        }
        return "SOLICITANTE".equals(motivo) ? "la persona titular" : "la persona elegida";
    }

    private static String fecha(JsonNode d) {
        String f = d.path("fecha").asText("");
        return f.isBlank() ? "turno" : LocalDate.parse(f).format(DMA);
    }

    /** «del sábado 19-12-2026 (Sábado mañana, 09:00–14:00)». */
    private static String turno(JsonNode d) {
        String f = d.path("fecha").asText("");
        String base = f.isBlank() ? "" : "del " + dia(f);
        String nombre = d.path("turno").asText("");
        if (nombre.isBlank()) {
            return base;
        }
        return base + " (" + nombre + ", " + d.path("horaInicio").asText() + "–" + d.path("horaFin").asText() + ")";
    }

    static String dia(String iso) {
        if (iso == null || iso.isBlank()) {
            return "";
        }
        LocalDate f = LocalDate.parse(iso);
        return f.getDayOfWeek().getDisplayName(TextStyle.FULL, ES) + " " + f.format(DMA);
    }

    private static String mes(int mes) {
        return mes < 1 || mes > 12 ? "" : java.time.Month.of(mes).getDisplayName(TextStyle.FULL, ES);
    }

    private static String ubicacion(JsonNode d) {
        String sucursal = d.path("sucursalDestino").asText("");
        String equipo = d.path("equipoDestino").asText("");
        if (sucursal.isBlank()) {
            return "otra sucursal";
        }
        return equipo.isBlank() ? sucursal : sucursal + " · equipo " + equipo;
    }
}
