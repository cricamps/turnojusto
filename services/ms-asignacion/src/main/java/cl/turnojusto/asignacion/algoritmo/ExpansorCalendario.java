package cl.turnojusto.asignacion.algoritmo;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Convierte los turnos tipo en los turnos concretos de un mes. Los días que son feriado
 * (nacional o de la región de la sucursal) o día especial de la sucursal no generan turnos
 * (CP-04 y CP-32); se informan como omitidos.
 */
public final class ExpansorCalendario {

    private ExpansorCalendario() {
    }

    /**
     * @param feriados fecha → nombre del feriado o día especial que aplica a la sucursal
     */
    public static Expansion expandir(YearMonth mes, List<TurnoTipo> tipos, Map<LocalDate, String> feriados) {
        List<TurnoFecha> turnos = new ArrayList<>();
        List<Omitido> omitidos = new ArrayList<>();
        for (LocalDate d = mes.atDay(1); !d.isAfter(mes.atEndOfMonth()); d = d.plusDays(1)) {
            for (TurnoTipo t : tipos) {
                if (!t.aplicaEn(d)) {
                    continue;
                }
                if (feriados.containsKey(d)) {
                    omitidos.add(new Omitido(t.id(), d, feriados.get(d)));
                } else {
                    turnos.add(new TurnoFecha(t, d));
                }
            }
        }
        turnos.sort(Comparator.comparing(TurnoFecha::fecha).thenComparing(f -> f.tipo().horaInicio())
                .thenComparing(TurnoFecha::configTurnoId));
        return new Expansion(List.copyOf(turnos), List.copyOf(omitidos));
    }

    /** Turnos del mes y turnos que no se generaron por feriado. */
    public record Expansion(List<TurnoFecha> turnos, List<Omitido> omitidos) {
    }

    /** Turno que no se generó porque la fecha es feriado o día especial. */
    public record Omitido(Long configTurnoId, LocalDate fecha, String motivo) {
    }
}
