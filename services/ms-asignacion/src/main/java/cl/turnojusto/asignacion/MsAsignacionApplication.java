package cl.turnojusto.asignacion;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Microservicio ms-asignacion de TurnoJusto.
 *
 * <p>Es dueño del esquema ASG en Oracle Autonomous Database. Genera la propuesta mensual de
 * turnos de un equipo con el algoritmo de asignación equitativa (F8), permite que el
 * coordinador la ajuste y la publica en ms-turnos. Para calcularla consulta, con el token del
 * usuario, los turnos tipo (ms-turnos), los feriados y el equipo (ms-organizacion) y los
 * integrantes y su disponibilidad (ms-empleados).</p>
 */
@SpringBootApplication
public class MsAsignacionApplication {

    public static void main(String[] args) {
        SpringApplication.run(MsAsignacionApplication.class, args);
    }
}
