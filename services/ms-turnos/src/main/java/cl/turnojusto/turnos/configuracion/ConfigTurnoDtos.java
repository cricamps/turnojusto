package cl.turnojusto.turnos.configuracion;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Objetos de entrada y salida de la configuración de turnos. */
public final class ConfigTurnoDtos {

    private static final String HORA = "^([01][0-9]|2[0-3]):[0-5][0-9]$";

    private ConfigTurnoDtos() {
    }

    /** Formulario de turno (pantalla P06 · Configuración de turnos). */
    public record ConfigTurnoRequest(
            @NotNull(message = "El equipo es obligatorio") Long equipoId,
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 60, message = "Máximo 60 caracteres") String nombre,
            @NotNull(message = "El día es obligatorio") @Min(value = 1, message = "Elige un día de lunes a domingo")
            @Max(value = 7, message = "Elige un día de lunes a domingo") Integer diaSemana,
            @NotNull(message = "La hora de inicio es obligatoria") @Pattern(regexp = HORA, message = "Usa el formato HH:MM")
            String horaInicio,
            @NotNull(message = "La hora de término es obligatoria") @Pattern(regexp = HORA, message = "Usa el formato HH:MM")
            String horaFin,
            @NotNull(message = "Indica cuántas personas requiere") @Min(value = 1, message = "Debe ser entre 1 y 20 personas")
            @Max(value = 20, message = "Debe ser entre 1 y 20 personas") Integer personasRequeridas,
            @NotNull(message = "La fecha de inicio de vigencia es obligatoria") LocalDate vigenteDesde,
            LocalDate vigenteHasta) {
    }

    /** Término de vigencia. */
    public record FinVigenciaRequest(@NotNull(message = "Indica la fecha de término") LocalDate vigenteHasta) {
    }

    /** Turno tal como lo consumen el frontend y ms-asignacion. */
    public record ConfigTurnoResponse(Long id, Long equipoId, Long sucursalId, String nombre, int diaSemana,
                                      String horaInicio, String horaFin, int personasRequeridas,
                                      LocalDate vigenteDesde, LocalDate vigenteHasta, boolean activo,
                                      boolean fueraDeHorario, Long version) {

        static ConfigTurnoResponse de(ConfigTurno c) {
            return new ConfigTurnoResponse(c.getId(), c.getEquipoId(), c.getSucursalId(), c.getNombre(),
                    c.getDiaSemana(), c.getHoraInicio(), c.getHoraFin(), c.getPersonasRequeridas(),
                    c.getVigenteDesde(), c.getVigenteHasta(), c.getActivo(), c.getFueraDeHorario(), c.getVersion());
        }
    }
}
