package cl.turnojusto.turnos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Microservicio ms-turnos de TurnoJusto.
 *
 * <p>Es dueño del esquema TUR en Oracle Autonomous Database: la configuración de los turnos
 * de cada equipo (día, horario y dotación, F5), los calendarios publicados con sus versiones,
 * las asignaciones de cada persona, el historial de cambios y el outbox de eventos
 * ({@code TurnoPublicado}). En el Sprint 3 suma los reemplazos (F10).</p>
 */
@SpringBootApplication
@EnableScheduling
public class MsTurnosApplication {

    public static void main(String[] args) {
        SpringApplication.run(MsTurnosApplication.class, args);
    }
}
