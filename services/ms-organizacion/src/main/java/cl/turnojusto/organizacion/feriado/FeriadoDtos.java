package cl.turnojusto.organizacion.feriado;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Objetos de entrada y salida de la API de feriados. */
public final class FeriadoDtos {

    private FeriadoDtos() {
    }

    /** Día especial de una sucursal (inventario, aniversario, cierre por obras, etc.). */
    public record DiaEspecialRequest(
            @NotNull(message = "La sucursal es obligatoria") Long sucursalId,
            @NotNull(message = "La fecha es obligatoria") LocalDate fecha,
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 100, message = "Máximo 100 caracteres") String nombre) {
    }

    /** Feriado o día especial; {@code editable} indica si el usuario puede eliminarlo. */
    public record FeriadoResponse(Long id, LocalDate fecha, String nombre, String alcance, String regionCodigo,
                                  Long sucursalId, boolean irrenunciable, boolean editable) {
    }
}
