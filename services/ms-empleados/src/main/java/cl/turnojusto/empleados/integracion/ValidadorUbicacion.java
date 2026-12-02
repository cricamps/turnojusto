package cl.turnojusto.empleados.integracion;

/**
 * Puerto de salida: confirma con ms-organizacion que la sucursal y el equipo existen, están
 * activos y pertenecen a la empresa del usuario (no hay llaves foráneas entre esquemas).
 */
public interface ValidadorUbicacion {

    /**
     * Valida la ubicación y devuelve sus nombres (para los avisos por correo). Los nombres
     * pueden venir vacíos si ms-organizacion no está configurado.
     */
    Ubicacion validar(Long sucursalId, Long equipoId);

    /** Nombres de la sucursal y del equipo validados. */
    record Ubicacion(String sucursal, String equipo) {

        public static final Ubicacion SIN_NOMBRES = new Ubicacion(null, null);
    }
}
