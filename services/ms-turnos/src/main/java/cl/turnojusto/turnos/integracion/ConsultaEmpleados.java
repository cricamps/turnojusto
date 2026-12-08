package cl.turnojusto.turnos.integracion;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/** Puerto de salida hacia ms-empleados. */
public interface ConsultaEmpleados {

    /** Identificadores de las personas que hoy pertenecen al equipo. */
    Set<Long> integrantes(Long equipoId);

    /** Personas activas de la empresa (directorio mínimo: nombre, sucursal y equipo). */
    List<Persona> directorio();

    /**
     * Correo de las personas indicadas y de los coordinadores de las sucursales indicadas, para
     * los avisos por correo (F11).
     */
    List<Contacto> contactos(Collection<Long> ids, Collection<Long> coordinadoresDeSucursales);

    /**
     * Personas de la empresa que registraron una restricción de disponibilidad («no puede», vacaciones,
     * licencia o permiso) que cubre la fecha (CP-30).
     */
    Set<Long> noDisponibles(LocalDate fecha);

    record Persona(Long id, String nombre, Long sucursalId, Long equipoId) {
    }

    record Contacto(Long id, String nombre, String correo, String rol, Long sucursalId) {
    }
}
