package cl.turnojusto.reportes;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Microservicio ms-reportes de TurnoJusto (F11).
 *
 * <p>Entrega el acumulado y el promedio mensual de turnos por persona, por sucursal y el
 * consolidado de la empresa, con los indicadores de equidad (cuota esperada, desviación,
 * excepciones y reemplazos), y los exporta a Excel. Un reemplazo suma el turno a quien lo cubrió,
 * no a quien estaba asignado.</p>
 */
@SpringBootApplication
public class MsReportesApplication {

    public static void main(String[] args) {
        SpringApplication.run(MsReportesApplication.class, args);
    }
}
