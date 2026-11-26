package cl.turnojusto.turnos.integracion;

import java.util.Set;

/** Puerto de salida hacia ms-empleados. */
public interface ConsultaEmpleados {

    /** Identificadores de las personas que hoy pertenecen al equipo. */
    Set<Long> integrantes(Long equipoId);
}
