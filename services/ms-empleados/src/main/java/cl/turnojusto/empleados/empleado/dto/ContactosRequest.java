package cl.turnojusto.empleados.empleado.dto;

import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Personas a las que ms-turnos debe avisar por correo (F11): las involucradas en un evento y los
 * coordinadores de las sucursales indicadas.
 */
public record ContactosRequest(@Size(max = 100) List<Long> ids, @Size(max = 20) List<Long> coordinadoresDeSucursales) {
}
