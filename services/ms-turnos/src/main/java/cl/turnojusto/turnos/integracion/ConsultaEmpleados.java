package cl.turnojusto.turnos.integracion;

import java.util.List;
import java.util.Set;

/** Puerto de salida hacia ms-empleados. */
public interface ConsultaEmpleados {

    /** Identificadores de las personas que hoy pertenecen al equipo. */
    Set<Long> integrantes(Long equipoId);

    /** Personas activas de la empresa (directorio mínimo: nombre, sucursal y equipo). */
    List<Persona> directorio();

    record Persona(Long id, String nombre, Long sucursalId, Long equipoId) {
    }
}
