package cl.turnojusto.empleados.empleado.dto;

import cl.turnojusto.empleados.empleado.Empleado;
import cl.turnojusto.empleados.seguridad.Rol;

/**
 * Entrada mínima del directorio de la empresa (F10). Solo expone lo necesario para elegir a
 * un compañero que cubra un turno: sin RUT, correo ni datos de contacto.
 */
public record DirectorioResponse(Long id, String nombre, Long sucursalId, Long equipoId, Rol rol) {

    public static DirectorioResponse de(Empleado e) {
        return new DirectorioResponse(e.getId(), e.getNombres() + " " + e.getApellidos(), e.getSucursalId(),
                e.getEquipoId(), e.getRol());
    }
}
