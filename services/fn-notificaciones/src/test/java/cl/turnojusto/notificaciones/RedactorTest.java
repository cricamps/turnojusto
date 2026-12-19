package cl.turnojusto.notificaciones;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RedactorTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private final Redactor redactor = new Redactor("https://turnojusto.xkcx.cl/");

    private static JsonNode json(String s) throws Exception {
        return JSON.readTree(s);
    }

    private static final String PERSONAS = """
            "destinatarios":[
              {"empleadoId":3002,"nombre":"Valentina Rojas","correo":"valentina@demo.cl","motivo":"SOLICITANTE"},
              {"empleadoId":3004,"nombre":"Benjamín Martínez","correo":"benjamin@demo.cl","motivo":"REEMPLAZANTE"},
              {"empleadoId":3001,"nombre":"Carlos Soto","correo":"carlos@demo.cl","motivo":"COORDINADOR"}]""";

    private static final String TURNO = """
            "fecha":"2026-12-19","turno":"Sábado mañana","horaInicio":"09:00","horaFin":"14:00","motivoSolicitud":"Control médico"
            """;

    @Test
    @DisplayName("TurnoPublicado: cada persona recibe solo sus turnos del mes, con día, nombre y horario")
    void publicado() throws Exception {
        List<Correo> c = redactor.redactar("TurnoPublicado", json("""
                {"equipo":"Cajas","anio":2026,"mes":12,"version":1,
                 "turnos":{"5001":{"nombre":"Viernes tarde","horaInicio":"17:00","horaFin":"21:00"}},
                 "asignaciones":[{"configTurnoId":5001,"fecha":"2026-12-04","empleadoId":3002},
                                 {"configTurnoId":5001,"fecha":"2026-12-11","empleadoId":3002},
                                 {"configTurnoId":5001,"fecha":"2026-12-04","empleadoId":3003}],
                 "destinatarios":[
                   {"empleadoId":3002,"nombre":"Valentina Rojas","correo":"valentina@demo.cl","motivo":"ASIGNADO"},
                   {"empleadoId":3003,"nombre":"Matías González","correo":"matias@demo.cl","motivo":"ASIGNADO"},
                   {"empleadoId":3009,"nombre":"Sin turnos","correo":"x@demo.cl","motivo":"ASIGNADO"},
                   {"empleadoId":3010,"nombre":"Sin correo","correo":"","motivo":"ASIGNADO"}]}"""));
        assertThat(c).hasSize(2);
        assertThat(c.get(0).asunto()).isEqualTo("Tus turnos de diciembre 2026 · Cajas");
        assertThat(c.get(0).texto()).contains("Hola Valentina:", "Tienes 2 turnos:", "viernes 04-12-2026 · Viernes tarde · 17:00–21:00",
                "viernes 11-12-2026", "https://turnojusto.xkcx.cl/mis-turnos");
        assertThat(c.get(1).texto()).contains("Tienes 1 turno:").doesNotContain("11-12-2026");
    }

    @Test
    @DisplayName("Una nueva versión del calendario usa otro asunto")
    void nuevaVersion() throws Exception {
        List<Correo> c = redactor.redactar("TurnoPublicado", json("""
                {"equipo":"Cajas","anio":2027,"mes":1,"version":2,"turnos":{},
                 "asignaciones":[{"configTurnoId":1,"fecha":"2027-01-08","empleadoId":1}],
                 "destinatarios":[{"empleadoId":1,"nombre":"Ana","correo":"a@demo.cl","motivo":"ASIGNADO"}]}"""));
        assertThat(c.get(0).asunto()).isEqualTo("Se actualizó tu calendario de enero 2027 · Cajas");
    }

    @Test
    @DisplayName("ReemplazoSolicitado: avisos distintos a la solicitante, a quien cubriría y al coordinador")
    void solicitado() throws Exception {
        List<Correo> c = redactor.redactar("ReemplazoSolicitado", json("{" + TURNO + "," + PERSONAS + "}"));
        assertThat(c).extracting(Correo::asunto).containsExactly(
                "Enviamos tu solicitud de reemplazo del 19-12-2026",
                "Valentina Rojas te pidió cubrir su turno del 19-12-2026",
                "Reemplazo por decidir: Valentina Rojas → Benjamín Martínez");
        assertThat(c.get(2).html()).contains("Control médico", "sábado 19-12-2026 (Sábado mañana, 09:00–14:00)",
                "href=\"https://turnojusto.xkcx.cl/reemplazos\"");
    }

    @Test
    @DisplayName("Entre sucursales también se avisa al coordinador de quien cubre")
    void solicitadoEntreSucursales() throws Exception {
        List<Correo> c = redactor.redactar("ReemplazoSolicitado", json("{" + TURNO + ",\"destinatarios\":["
                + "{\"empleadoId\":3004,\"nombre\":\"Benjamín Martínez\",\"correo\":\"b@demo.cl\",\"motivo\":\"REEMPLAZANTE\"},"
                + "{\"empleadoId\":3020,\"nombre\":\"Rosa Díaz\",\"correo\":\"r@demo.cl\",\"motivo\":\"COORDINADOR_REEMPLAZANTE\"}]}"));
        assertThat(c.get(1).asunto()).isEqualTo("Autoriza que Benjamín Martínez cubra un turno en otra sucursal");
    }

    @Test
    @DisplayName("CP-08 y CP-28: aprobado, rechazado (con el motivo del coordinador), parcial, cancelado y vencido")
    void decisiones() throws Exception {
        assertThat(redactor.redactar("ReemplazoAprobado", json("{" + TURNO + "," + PERSONAS + "}")))
                .extracting(Correo::asunto).containsExactly(
                        "Reemplazo aprobado: Benjamín Martínez cubrirá tu turno del 19-12-2026",
                        "Cubrirás el turno del 19-12-2026");
        List<Correo> rechazo = redactor.redactar("ReemplazoRechazado",
                json("{" + TURNO + ",\"comentario\":\"Ese día hay inventario\"," + PERSONAS + "}"));
        assertThat(rechazo).hasSize(2);
        assertThat(rechazo.get(0).texto()).contains("Motivo del coordinador: Ese día hay inventario");
        assertThat(redactor.redactar("ReemplazoAprobacionParcial", json("{" + TURNO + "," + PERSONAS + "}")))
                .hasSize(1).first().extracting(Correo::para).isEqualTo("valentina@demo.cl");
        assertThat(redactor.redactar("ReemplazoCancelado", json("{" + TURNO + "," + PERSONAS + "}")))
                .hasSize(1).first().extracting(Correo::asunto)
                .isEqualTo("Valentina Rojas canceló la solicitud de reemplazo del 19-12-2026");
        assertThat(redactor.redactar("ReemplazoVencido", json("{" + TURNO + "," + PERSONAS + "}")))
                .hasSize(1).first().extracting(Correo::asunto)
                .isEqualTo("Tu solicitud de reemplazo del 19-12-2026 venció");
    }

    @Test
    @DisplayName("CP-09: TurnoReasignado avisa a quien recibe el turno liberado")
    void reasignado() throws Exception {
        List<Correo> c = redactor.redactar("TurnoReasignado", json("""
                {"fecha":"2026-12-18","turno":"Viernes tarde","horaInicio":"17:00","horaFin":"21:00","destinatarios":[
                   {"empleadoId":3004,"nombre":"Benjamín Martínez","correo":"b@demo.cl","motivo":"ASIGNADO"}]}"""));
        assertThat(c).hasSize(1);
        assertThat(c.get(0).asunto()).isEqualTo("Se te asignó un turno el 18-12-2026");
        assertThat(c.get(0).texto()).contains("viernes 18-12-2026 (Viernes tarde, 17:00–21:00)");
    }

    @Test
    @DisplayName("CP-09: el traslado avisa a la persona y a los coordinadores de destino y de origen")
    void traslado() throws Exception {
        List<Correo> c = redactor.redactar("EmpleadoTrasladado", json("""
                {"nombre":"Ana Pérez","fechaEfectiva":"2026-12-07","sucursalDestino":"Maipú","equipoDestino":"Bodega",
                 "destinatarios":[
                   {"empleadoId":50,"nombre":"Ana Pérez","correo":"ana@demo.cl","motivo":"TRASLADADO"},
                   {"empleadoId":60,"nombre":"Carla Ríos","correo":"carla@demo.cl","motivo":"COORDINADOR_DESTINO"},
                   {"empleadoId":61,"nombre":"Óscar Lagos","correo":"oscar@demo.cl","motivo":"COORDINADOR_ORIGEN"}]}"""));
        assertThat(c).extracting(Correo::asunto).containsExactly("Tu traslado a Maipú · equipo Bodega",
                "Ana Pérez se incorpora a Maipú · equipo Bodega", "Ana Pérez deja tu sucursal");
        assertThat(c.get(0).texto()).contains("Desde el lunes 07-12-2026");
    }

    @Test
    @DisplayName("CP-15: la desactivación avisa al coordinador; los textos escapan el HTML")
    void desactivacionYEscape() throws Exception {
        List<Correo> c = redactor.redactar("EmpleadoDesactivado", json("""
                {"nombre":"<b>Pepe</b>","fechaDesactivacion":"2026-12-10","destinatarios":[
                   {"empleadoId":61,"nombre":"Óscar Lagos","correo":"oscar@demo.cl","motivo":"COORDINADOR_ORIGEN"}]}"""));
        assertThat(c).hasSize(1);
        assertThat(c.get(0).html()).contains("&lt;b&gt;Pepe&lt;/b&gt;").doesNotContain("<b>Pepe");
        assertThat(redactor.redactar("Desconocido", json("{" + PERSONAS + "}"))).isEmpty();
    }

    @Test
    @DisplayName("D-EMAIL: el alta de un empleado envía la bienvenida con cómo iniciar sesión")
    void bienvenidaAlRegistrar() throws Exception {
        List<Correo> c = redactor.redactar("EmpleadoRegistrado", json("""
                {"nombre":"Ana Pérez","destinatarios":[
                   {"empleadoId":50,"nombre":"Ana","correo":"ana@demo.cl","motivo":"NUEVO"}]}"""));
        assertThat(c).hasSize(1);
        assertThat(c.get(0).asunto()).isEqualTo("Tu cuenta de TurnoJusto ya está creada");
        assertThat(c.get(0).texto()).contains("correo corporativo de Microsoft");
        assertThat(c.get(0).html()).contains("https://turnojusto.xkcx.cl");
    }
}
