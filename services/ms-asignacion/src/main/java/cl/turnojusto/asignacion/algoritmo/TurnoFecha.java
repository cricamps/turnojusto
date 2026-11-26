package cl.turnojusto.asignacion.algoritmo;

import java.time.LocalDate;

/** Un turno concreto del mes: un turno tipo en una fecha, con su dotación. */
public record TurnoFecha(TurnoTipo tipo, LocalDate fecha) {

    public int personas() {
        return tipo.personas();
    }

    public Long configTurnoId() {
        return tipo.id();
    }
}
