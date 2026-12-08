package cl.turnojusto.empleados.disponibilidad;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** Objetos de entrada y salida de la API de disponibilidad. */
public final class DisponibilidadDtos {

    private DisponibilidadDtos() {
    }

    /** Registro de fechas sin disponibilidad. El motivo no debe contener datos de salud. */
    public record DisponibilidadRequest(
            @NotNull(message = "La fecha de inicio es obligatoria") LocalDate fechaDesde,
            @NotNull(message = "La fecha de término es obligatoria") LocalDate fechaHasta,
            @NotNull(message = "El tipo es obligatorio") TipoRestriccion tipo,
            @Size(max = 200, message = "Máximo 200 caracteres") String motivo) {
    }

    /** Personas sin disponibilidad en una fecha (CP-30): solo identificadores. */
    public record NoDisponiblesResponse(LocalDate fecha, List<Long> empleadoIds) {
    }

    public record DisponibilidadResponse(Long id, Long empleadoId, LocalDate fechaDesde, LocalDate fechaHasta,
                                         TipoRestriccion tipo, String motivo, boolean eliminable) {
    }
}
