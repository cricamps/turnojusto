package cl.turnojusto.empleados.disponibilidad;

/** Tipos de restricción de disponibilidad (EMP.DISPONIBILIDAD.TIPO). */
public enum TipoRestriccion {
    /** La persona avisa que no puede ese día. */
    NO_PUEDE,
    VACACIONES,
    /** Licencia médica u otra; el motivo no debe incluir datos de salud. */
    LICENCIA,
    PERMISO;

    /** El Empleado registra por sí mismo "no puede" y vacaciones; licencias y permisos los registra su jefatura. */
    public boolean laPuedeRegistrarElEmpleado() {
        return this == NO_PUEDE || this == VACACIONES;
    }
}
