package cl.turnojusto.reportes.reporte;

import static org.assertj.core.api.Assertions.assertThat;

import cl.turnojusto.reportes.integracion.FuentesReportes.Cuota;
import cl.turnojusto.reportes.integracion.FuentesReportes.Equipo;
import cl.turnojusto.reportes.integracion.FuentesReportes.Persona;
import cl.turnojusto.reportes.integracion.FuentesReportes.ReemplazoAprobado;
import cl.turnojusto.reportes.integracion.FuentesReportes.Sucursal;
import cl.turnojusto.reportes.integracion.FuentesReportes.TurnoPublicado;
import cl.turnojusto.reportes.reporte.CalculadoraEquidad.Entrada;
import cl.turnojusto.reportes.reporte.CalculadoraEquidad.Resultado;
import cl.turnojusto.reportes.reporte.ReporteDtos.FilaPersona;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CalculadoraEquidadTest {

    private static final YearMonth DIC = YearMonth.of(2026, 12);
    private static final List<Persona> DIRECTORIO = List.of(
            new Persona(1L, "Ana Soto", 1001L, 2001L), new Persona(2L, "Benjamín Ruiz", 1001L, 2001L),
            new Persona(3L, "Carla Díaz", 1001L, 2001L), new Persona(9L, "Antonia Pérez", 1002L, 2003L));
    private static final List<Sucursal> SUCURSALES = List.of(new Sucursal(1001L, "Casa Matriz"),
            new Sucursal(1002L, "Maipú"));
    private static final List<Equipo> EQUIPOS = List.of(new Equipo(2001L, 1001L, "Cajas"),
            new Equipo(2003L, 1002L, "Cajas Maipú"));

    private static TurnoPublicado turno(long id, int dia, long titular, long cubre, boolean excepcion) {
        return new TurnoPublicado(id, 900L, 77L, 2001L, 1001L, LocalDate.of(2026, 12, dia), 5001L, titular, cubre,
                titular == cubre ? "ASIGNADO" : "REEMPLAZADO", excepcion);
    }

    private static FilaPersona fila(Resultado r, long id) {
        return r.personas().stream().filter(f -> f.empleadoId() == id).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("CP-05: cuota e del mes, desviación d = cubiertos − e y criterio |d| ≤ 1")
    void cuotaYDesviacion() {
        // 6 turnos-persona; cuotas 2,4 / 2,4 / 1,2 (capacidades 4, 4, 2)
        List<TurnoPublicado> turnos = List.of(turno(1, 4, 1, 1, false), turno(2, 4, 2, 2, false),
                turno(3, 11, 1, 1, false), turno(4, 11, 3, 3, false), turno(5, 18, 2, 2, false),
                turno(6, 18, 1, 1, false));
        Map<Long, List<Cuota>> cuotas = Map.of(77L, List.of(new Cuota(1L, 4, 2.4), new Cuota(2L, 4, 2.4),
                new Cuota(3L, 2, 1.2)));
        Resultado r = CalculadoraEquidad.calcular(new Entrada(DIC, DIC, turnos, List.of(), cuotas, DIRECTORIO,
                SUCURSALES, EQUIPOS));
        assertThat(fila(r, 1).cubiertos()).isEqualTo(3);
        assertThat(fila(r, 1).desviacion()).isEqualTo(0.6);
        assertThat(fila(r, 3).desviacion()).isEqualTo(-0.2);
        assertThat(fila(r, 1).equipo()).isEqualTo("Cajas");
        assertThat(r.consolidado().turnosPersona()).isEqualTo(6);
        assertThat(r.consolidado().desviacionMaxima()).isEqualTo(0.6);
        assertThat(r.consolidado().cumpleCriterio()).isTrue();
        assertThat(r.sucursales()).singleElement().satisfies(s -> {
            assertThat(s.nombre()).isEqualTo("Casa Matriz");
            assertThat(s.promedioPorPersona()).isEqualTo(2.0);
        });
    }

    @Test
    @DisplayName("CP-08: un reemplazo suma el turno a quien lo cubrió, no a quien estaba asignado")
    void reemplazoSumaAQuienCubre() {
        List<TurnoPublicado> turnos = List.of(turno(1, 4, 1, 9, false), turno(2, 4, 2, 2, false));
        List<ReemplazoAprobado> reemplazos = List.of(new ReemplazoAprobado(1L, 1L, 9L, "ENTRE_SUCURSALES", 1001L, 1002L));
        Map<Long, List<Cuota>> cuotas = Map.of(77L, List.of(new Cuota(1L, 4, 1.0), new Cuota(2L, 4, 1.0)));
        Resultado r = CalculadoraEquidad.calcular(new Entrada(DIC, DIC, turnos, reemplazos, cuotas, DIRECTORIO,
                SUCURSALES, EQUIPOS));
        assertThat(fila(r, 1).asignados()).isEqualTo(1);
        assertThat(fila(r, 1).cubiertos()).isZero();
        assertThat(fila(r, 1).reemplazosDados()).isEqualTo(1);
        assertThat(fila(r, 1).desviacion()).isEqualTo(-1.0);
        assertThat(fila(r, 9).cubiertos()).isEqualTo(1);
        assertThat(fila(r, 9).reemplazosRecibidos()).isEqualTo(1);
        assertThat(fila(r, 9).sucursal()).isEqualTo("Maipú");
        assertThat(r.consolidado().reemplazosEntreSucursales()).isEqualTo(1);
        assertThat(r.porMes()).singleElement().satisfies(m -> assertThat(m.reemplazos()).isEqualTo(1));
    }

    @Test
    @DisplayName("Excepciones sobre 5 % o |d| > 1 no cumplen el criterio")
    void noCumple() {
        List<TurnoPublicado> turnos = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            turnos.add(turno(i, (i % 4) + 1, 1, 1, i == 1));
        }
        Map<Long, List<Cuota>> cuotas = Map.of(77L, List.of(new Cuota(1L, 4, 5.0), new Cuota(2L, 4, 5.0)));
        Resultado r = CalculadoraEquidad.calcular(new Entrada(DIC, DIC, turnos, List.of(), cuotas, DIRECTORIO,
                SUCURSALES, EQUIPOS));
        assertThat(r.consolidado().pctExcepciones()).isEqualTo(10.0);
        assertThat(r.consolidado().desviacionMaxima()).isEqualTo(5.0);
        assertThat(r.consolidado().cumpleCriterio()).isFalse();
        assertThat(fila(r, 2).cubiertos()).isZero();
    }

    @Test
    @DisplayName("Sin propuesta asociada la cuota se reparte en partes iguales y se avisa; meses sin datos aparecen en cero")
    void sinPropuesta() {
        List<TurnoPublicado> turnos = List.of(
                new TurnoPublicado(1L, 901L, null, 2001L, 1001L, LocalDate.of(2026, 12, 4), 5001L, 1L, 1L, "ASIGNADO", false),
                new TurnoPublicado(2L, 901L, null, 2001L, 1001L, LocalDate.of(2026, 12, 4), 5001L, 2L, 2L, "ASIGNADO", false));
        Resultado r = CalculadoraEquidad.calcular(new Entrada(YearMonth.of(2026, 11), DIC, turnos, List.of(), Map.of(),
                DIRECTORIO, SUCURSALES, EQUIPOS));
        assertThat(fila(r, 1).cuotaEsperada()).isEqualTo(1.0);
        assertThat(fila(r, 1).promedioMensual()).isEqualTo(0.5);
        assertThat(r.avisos()).anyMatch(a -> a.contains("partes iguales"));
        assertThat(r.porMes()).hasSize(2);
        assertThat(r.porMes().get(0).turnosPersona()).isZero();
    }

    @Test
    @DisplayName("Sin calendarios publicados el reporte viene vacío con aviso")
    void vacio() {
        Resultado r = CalculadoraEquidad.calcular(new Entrada(DIC, DIC, List.of(), List.of(), Map.of(), DIRECTORIO,
                SUCURSALES, EQUIPOS));
        assertThat(r.personas()).isEmpty();
        assertThat(r.consolidado().cumpleCriterio()).isFalse();
        assertThat(r.avisos()).anyMatch(a -> a.contains("No hay calendarios"));
    }
}
