package cl.turnojusto.notificaciones;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProcesadorEventosTest {

    static final String APROBADO = """
            {"eventoId":"evt-001","tipoEvento":"ReemplazoAprobado","empresaId":1000,"agregadoId":55,
             "origen":"ms-turnos","datos":{"reemplazoId":55,"fecha":"2026-12-19","turno":"Sábado mañana",
             "horaInicio":"09:00","horaFin":"14:00","destinatarios":[
               {"empleadoId":3002,"nombre":"Valentina Rojas","correo":"valentina@demo.cl","motivo":"SOLICITANTE"},
               {"empleadoId":3004,"nombre":"Benjamín Martínez","correo":"benjamin@demo.cl","motivo":"REEMPLAZANTE"}]}}
            """;

    private final Fakes.Registro registro = new Fakes.Registro();
    private final Fakes.Buzon buzon = new Fakes.Buzon();
    private final List<String> log = new ArrayList<>();

    private ProcesadorEventos procesador(String redirigir) {
        return new ProcesadorEventos(registro, buzon, new Redactor("https://turnojusto.xkcx.cl"), redirigir);
    }

    @Test
    @DisplayName("CP-08: un reemplazo aprobado avisa por correo a la solicitante y a quien cubre")
    void enviaLosCorreos() {
        var r = procesador("").procesar(APROBADO, log::add);
        assertThat(r.correos()).isEqualTo(2);
        assertThat(buzon.enviados).extracting(Correo::para).containsExactly("valentina@demo.cl", "benjamin@demo.cl");
        assertThat(registro.procesados).containsEntry("evt-001", 1);
    }

    @Test
    @DisplayName("CP-16: el mismo evento reenviado dos veces no duplica los correos y se descarta sin error")
    void idempotente() {
        ProcesadorEventos p = procesador("");
        p.procesar(APROBADO, log::add);
        var segundo = p.procesar(APROBADO, log::add);
        var tercero = p.procesar(APROBADO, log::add);
        assertThat(segundo.duplicado()).isTrue();
        assertThat(tercero.duplicado()).isTrue();
        assertThat(buzon.enviados).hasSize(2);
        assertThat(registro.procesados).containsEntry("evt-001", 1);
        assertThat(log).anyMatch(l -> l.contains("ya procesado"));
    }

    @Test
    @DisplayName("Si el envío falla, el evento no queda registrado y Service Bus lo reintenta")
    void falloSeReintenta() {
        buzon.fallarLasPrimeras = 1;
        ProcesadorEventos p = procesador("");
        assertThatThrownBy(() -> p.procesar(APROBADO, log::add)).isInstanceOf(IllegalStateException.class);
        assertThat(registro.procesados).isEmpty();
        p.procesar(APROBADO, log::add);
        assertThat(registro.procesados).containsEntry("evt-001", 1);
    }

    @Test
    @DisplayName("En QA todos los correos van al buzón de pruebas con el destinatario original a la vista")
    void redireccionQa() {
        procesador("buzon.qa@turnojusto.cl").procesar(APROBADO, log::add);
        assertThat(buzon.enviados).extracting(Correo::para).containsOnly("buzon.qa@turnojusto.cl");
        assertThat(buzon.enviados.get(0).asunto()).startsWith("[QA → valentina@demo.cl] ");
        assertThat(buzon.enviados.get(0).html()).contains("Destinatario original: Valentina Rojas &lt;valentina@demo.cl&gt;");
    }

    @Test
    @DisplayName("Un mensaje sin identificador o que no es JSON se rechaza (va a mensajes muertos)")
    void mensajeInvalido() {
        assertThatThrownBy(() -> procesador("").procesar("no es json", log::add))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> procesador("").procesar("{\"datos\":{}}", log::add))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Un tipo de evento sin aviso se marca procesado sin enviar correos")
    void tipoSinAviso() {
        var r = procesador("").procesar("{\"eventoId\":\"e9\",\"tipoEvento\":\"EmpleadoRegistrado\",\"datos\":{}}",
                log::add);
        assertThat(r.correos()).isZero();
        assertThat(buzon.enviados).isEmpty();
        assertThat(registro.procesados).containsKey("e9");
    }
}
