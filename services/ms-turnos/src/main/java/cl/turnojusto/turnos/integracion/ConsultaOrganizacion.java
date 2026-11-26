package cl.turnojusto.turnos.integracion;

/** Puerto de salida hacia ms-organizacion (no hay llaves foráneas entre esquemas). */
public interface ConsultaOrganizacion {

    /** Equipo visible para el usuario; lanza 404 si no existe o es de otra sucursal. */
    Equipo equipo(Long equipoId);

    /** Sucursal con su horario. */
    Sucursal sucursal(Long sucursalId);

    record Equipo(Long id, Long sucursalId, String nombre, String estado) {
    }

    record Sucursal(Long id, String nombre, String horaApertura, String horaCierre, String estado) {
    }
}
