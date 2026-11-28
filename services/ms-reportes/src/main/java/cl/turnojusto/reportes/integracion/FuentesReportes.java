package cl.turnojusto.reportes.integracion;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Puerto de salida: datos que ms-reportes lee de los otros microservicios, siempre con el token
 * del usuario, así que cada servicio aplica sus propias reglas de visibilidad por rol.
 */
public interface FuentesReportes {

    /** ms-turnos: turnos de los calendarios publicados del rango. */
    List<TurnoPublicado> turnosPublicados(YearMonth desde, YearMonth hasta);

    /** ms-turnos: reemplazos aprobados del rango. */
    List<ReemplazoAprobado> reemplazosAprobados(YearMonth desde, YearMonth hasta);

    /** ms-asignacion: cuotas de la propuesta con que se publicó un calendario. */
    List<Cuota> cuotas(Long propuestaId);

    /** ms-empleados: directorio de personas activas (nombre, sucursal y equipo). */
    List<Persona> directorio();

    /** ms-organizacion: sucursales visibles. */
    List<Sucursal> sucursales();

    /** ms-organizacion: equipos visibles. */
    List<Equipo> equipos();

    record TurnoPublicado(Long asignacionId, Long calendarioId, Long propuestaId, Long equipoId, Long sucursalId,
                          LocalDate fecha, Long configTurnoId, Long empleadoId, Long cubiertoPor, String estado,
                          boolean esExcepcion) {
    }

    record ReemplazoAprobado(Long asignacionId, Long solicitanteId, Long reemplazanteId, String tipo,
                             Long sucursalId, Long sucursalReemplazanteId) {
    }

    record Cuota(Long empleadoId, int capacidad, double cuotaEsperada) {
    }

    record Persona(Long id, String nombre, Long sucursalId, Long equipoId) {
    }

    record Sucursal(Long id, String nombre) {
    }

    record Equipo(Long id, Long sucursalId, String nombre) {
    }
}
