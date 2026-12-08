package cl.turnojusto.empleados.disponibilidad;

import cl.turnojusto.empleados.comun.ConflictoException;
import cl.turnojusto.empleados.comun.RecursoNoEncontradoException;
import cl.turnojusto.empleados.comun.ReglaNegocioException;
import cl.turnojusto.empleados.disponibilidad.DisponibilidadDtos.DisponibilidadRequest;
import cl.turnojusto.empleados.disponibilidad.DisponibilidadDtos.DisponibilidadResponse;
import cl.turnojusto.empleados.empleado.Empleado;
import cl.turnojusto.empleados.empleado.EmpleadoRepository;
import cl.turnojusto.empleados.empleado.EstadoEmpleado;
import cl.turnojusto.empleados.seguridad.ContextoUsuario;
import cl.turnojusto.empleados.seguridad.Rol;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Disponibilidad de los empleados (F7): fechas en que no pueden cubrir turnos. ms-asignacion
 * las consulta al generar la propuesta y no asigna turnos en esas fechas (CP-14).
 *
 * <p>Quién puede registrar: el Empleado, sus propios "no puede" y vacaciones desde hoy en
 * adelante; el Coordinador, cualquier tipo para las personas de su sucursal; el Administrador,
 * para toda la empresa. Dos restricciones de una misma persona no se pueden cruzar.</p>
 */
@Service
public class DisponibilidadService {

    private static final int MAXIMO_DIAS = 366;

    private final DisponibilidadRepository restricciones;
    private final EmpleadoRepository empleados;
    private final Clock reloj;

    public DisponibilidadService(DisponibilidadRepository restricciones, EmpleadoRepository empleados,
                                 Optional<Clock> reloj) {
        this.restricciones = restricciones;
        this.empleados = empleados;
        this.reloj = reloj.orElse(Clock.systemDefaultZone());
    }

    @Transactional(readOnly = true)
    public List<DisponibilidadResponse> listar(ContextoUsuario ctx, Long empleadoId) {
        cargarVisible(ctx, empleadoId);
        return restricciones.findByEmpresaIdAndEmpleadoIdOrderByFechaDesdeDesc(ctx.empresaId(), empleadoId).stream()
                .map(d -> aRespuesta(ctx, d)).toList();
    }

    @Transactional
    public DisponibilidadResponse registrar(ContextoUsuario ctx, Long empleadoId, DisponibilidadRequest req) {
        Empleado e = cargarVisible(ctx, empleadoId);
        if (e.getEstado() != EstadoEmpleado.ACTIVO) {
            throw new ReglaNegocioException("El empleado está inactivo");
        }
        if (req.fechaHasta().isBefore(req.fechaDesde())) {
            throw new ReglaNegocioException("La fecha de término no puede ser anterior a la de inicio");
        }
        if (req.fechaDesde().plusDays(MAXIMO_DIAS).isBefore(req.fechaHasta())) {
            throw new ReglaNegocioException("El rango no puede superar un año");
        }
        if (ctx.rol() == Rol.EMPLEADO) {
            if (!req.tipo().laPuedeRegistrarElEmpleado()) {
                throw new ReglaNegocioException("Las licencias y permisos los registra tu coordinador");
            }
            if (req.fechaDesde().isBefore(hoy())) {
                throw new ReglaNegocioException("Solo puedes registrar fechas desde hoy en adelante");
            }
        }
        if (restricciones.existeCruce(empleadoId, req.fechaDesde(), req.fechaHasta())) {
            throw new ConflictoException("Ya hay una restricción registrada que se cruza con esas fechas");
        }
        Disponibilidad d = new Disponibilidad(ctx.empresaId(), e.getSucursalId(), empleadoId, req.fechaDesde(),
                req.fechaHasta(), req.tipo(), req.motivo());
        d.auditar(ctx.oid());
        return aRespuesta(ctx, restricciones.save(d));
    }

    @Transactional
    public void eliminar(ContextoUsuario ctx, Long empleadoId, Long id) {
        cargarVisible(ctx, empleadoId);
        Disponibilidad d = restricciones.findByIdAndEmpresaIdAndEmpleadoId(id, ctx.empresaId(), empleadoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La restricción no existe"));
        if (!eliminable(ctx, d)) {
            throw new ReglaNegocioException("Solo puedes eliminar restricciones que aún no comienzan");
        }
        restricciones.delete(d);
    }

    /** Restricciones del equipo en un rango; la consume ms-asignacion con el token del coordinador. */
    @Transactional(readOnly = true)
    public List<DisponibilidadResponse> delEquipo(ContextoUsuario ctx, Long equipoId, LocalDate desde, LocalDate hasta) {
        if (hasta.isBefore(desde)) {
            throw new ReglaNegocioException("El rango de fechas no es válido");
        }
        Long sucursal = ctx.rol() == Rol.ADMINISTRADOR ? null : ctx.sucursalId();
        return restricciones.delEquipo(ctx.empresaId(), equipoId, sucursal, desde, hasta).stream()
                .map(d -> aRespuesta(ctx, d)).toList();
    }

    /**
     * Quiénes de la empresa no pueden cubrir turnos en la fecha (CP-30). Solo entrega identificadores,
     * sin tipo ni motivo, para que cualquier rol pueda filtrar a los reemplazantes de otra sucursal
     * sin ver el detalle de la restricción.
     */
    @Transactional(readOnly = true)
    public List<Long> noDisponibles(ContextoUsuario ctx, LocalDate fecha) {
        return restricciones.noDisponiblesEl(ctx.empresaId(), fecha);
    }

    private boolean eliminable(ContextoUsuario ctx, Disponibilidad d) {
        return ctx.rol() != Rol.EMPLEADO || d.getFechaDesde().isAfter(hoy());
    }

    private DisponibilidadResponse aRespuesta(ContextoUsuario ctx, Disponibilidad d) {
        return new DisponibilidadResponse(d.getId(), d.getEmpleadoId(), d.getFechaDesde(), d.getFechaHasta(),
                d.getTipo(), d.getMotivo(), eliminable(ctx, d));
    }

    private LocalDate hoy() {
        return LocalDate.now(reloj);
    }

    /** Misma regla de visibilidad que la ficha: Admin toda la empresa, Coordinador su sucursal, Empleado la suya. */
    private Empleado cargarVisible(ContextoUsuario ctx, Long empleadoId) {
        Empleado e = empleados.findByIdAndEmpresaId(empleadoId, ctx.empresaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("El empleado no existe"));
        boolean visible = switch (ctx.rol()) {
            case ADMINISTRADOR -> true;
            case COORDINADOR -> Objects.equals(e.getSucursalId(), ctx.sucursalId());
            case EMPLEADO -> Objects.equals(e.getId(), ctx.empleadoId());
        };
        if (!visible) {
            throw new RecursoNoEncontradoException("El empleado no existe");
        }
        return e;
    }
}
