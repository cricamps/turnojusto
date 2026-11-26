package cl.turnojusto.asignacion.integracion;

import java.time.LocalDate;
import java.util.List;

/**
 * Puerto de salida: datos que el algoritmo necesita de otros microservicios. No hay llaves
 * foráneas ni consultas entre esquemas; todo se pide por API con el token del usuario.
 */
public interface FuentesAsignacion {

    /** Equipo (ms-organizacion). Responde 404 si no es visible para el usuario. */
    Equipo equipo(Long equipoId);

    /** Feriados nacionales, de la región de la sucursal y días especiales de la sucursal (ms-organizacion). */
    List<Feriado> feriados(Long sucursalId, LocalDate desde, LocalDate hasta);

    /** Integrantes actuales del equipo, activos e inactivos (ms-empleados). */
    List<Integrante> integrantes(Long equipoId);

    /** Restricciones de disponibilidad del equipo en el rango (ms-empleados). */
    List<Restriccion> restricciones(Long equipoId, LocalDate desde, LocalDate hasta);

    /** Turnos tipo del equipo (ms-turnos). */
    List<ConfigTurno> turnos(Long equipoId);

    /** Publica el calendario en ms-turnos y devuelve su identificador y versión. */
    CalendarioPublicado publicar(SolicitudPublicacion solicitud);

    record Equipo(Long id, Long sucursalId, String nombre, String estado) {
    }

    record Feriado(LocalDate fecha, String nombre, String alcance) {
    }

    record Integrante(Long id, String nombres, String apellidos, LocalDate fechaIngresoRotacion, String estado,
                      LocalDate fechaDesactivacion, Long equipoId) {
    }

    record Restriccion(Long empleadoId, LocalDate fechaDesde, LocalDate fechaHasta, String tipo) {
    }

    record ConfigTurno(Long id, String nombre, int diaSemana, String horaInicio, String horaFin,
                       int personasRequeridas, LocalDate vigenteDesde, LocalDate vigenteHasta, boolean activo) {
    }

    record SolicitudPublicacion(Long equipoId, int anio, int mes, Long propuestaId,
                                List<AsignacionPublicada> asignaciones) {
    }

    record AsignacionPublicada(Long configTurnoId, LocalDate fecha, Long empleadoId, boolean esExcepcion,
                               String motivoExcepcion, Long empleadoOriginalId) {
    }

    record CalendarioPublicado(Long id, int version) {
    }
}
