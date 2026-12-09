package cl.turnojusto.asignacion.propuesta;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDate;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.TestPropertySource;

/**
 * O-8 (S8) · D-16: guardar una propuesta debe enviar las filas en lotes y no una por una.
 * Con IDENTITY, Hibernate preparaba una sentencia por fila (cada una, un viaje de AWS a Oracle Cloud);
 * con secuencias de 50 y jdbc.batch_size = 50, 1 propuesta + 50 cuotas + 250 detalles se guardan
 * con unas pocas decenas de sentencias. Se usa H2 en modo Oracle con el mismo esquema ASG.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:asg;MODE=Oracle;INIT=CREATE SCHEMA IF NOT EXISTS ASG",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
class PersistenciaPorLotesTest {

    private static final int PERSONAS = 50;
    private static final int DETALLES = 250;

    @Autowired
    private PropuestaRepository propuestas;

    @Autowired
    private EntityManager em;

    @Autowired
    private EntityManagerFactory emf;

    private Statistics estadisticas;

    @BeforeEach
    void limpiarEstadisticas() {
        estadisticas = emf.unwrap(SessionFactory.class).getStatistics();
        estadisticas.clear();
    }

    @Test
    void guardaLaPropuestaDeUnEquipoGrandeEnLotes() {
        Propuesta p = new Propuesta(1L, 10L, 2001L, 2027, 2, "oid-prueba");
        for (long persona = 1; persona <= PERSONAS; persona++) {
            p.agregar(new PropuestaCuota(1L, persona, 20, 5.0, 5, 0.0, 0.0));
        }
        LocalDate inicio = LocalDate.of(2027, 2, 1);
        for (int i = 0; i < DETALLES; i++) {
            p.agregar(new PropuestaDetalle(1L, 100L + i % 5, inicio.plusDays(i % 28), 1L + i % PERSONAS, false, null));
        }

        p.registrarIndicadores(DETALLES, PERSONAS * 20, 0.4, 0.0, 30, 0);
        propuestas.save(p);
        em.flush();

        int filas = 1 + PERSONAS + DETALLES;
        assertThat(estadisticas.getEntityInsertCount()).isEqualTo(filas);
        // Con IDENTITY serían 301 sentencias (una por fila). Con lotes de 50: 1 + 1 + 5 lotes de inserción
        // y las lecturas de secuencia (1 + 1 + 5 reservas de 50 identificadores).
        assertThat(estadisticas.getPrepareStatementCount())
                .as("sentencias preparadas para guardar %d filas", filas)
                .isLessThanOrEqualTo(20);
        System.out.printf("O-8 guardado por lotes: %d filas con %d sentencias preparadas%n", filas,
                estadisticas.getPrepareStatementCount());
    }
}
