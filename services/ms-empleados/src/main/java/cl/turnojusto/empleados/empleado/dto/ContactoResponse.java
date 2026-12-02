package cl.turnojusto.empleados.empleado.dto;

import cl.turnojusto.empleados.empleado.Empleado;
import cl.turnojusto.empleados.seguridad.Rol;

/**
 * Datos de contacto para un aviso por correo. Solo se entregan a otro microservicio que los
 * pide para armar un evento; la interfaz web no los muestra.
 */
public record ContactoResponse(Long id, String nombre, String correo, Rol rol, Long sucursalId) {

    public static ContactoResponse de(Empleado e) {
        return new ContactoResponse(e.getId(), e.getNombres() + " " + e.getApellidos(), e.getCorreo(), e.getRol(),
                e.getSucursalId());
    }
}
