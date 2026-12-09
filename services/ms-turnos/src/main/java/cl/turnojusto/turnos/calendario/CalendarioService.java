package cl.turnojusto.turnos.calendario;

import cl.turnojusto.turnos.calendario.CalendarioDtos.AsignacionRequest;
import cl.turnojusto.turnos.calendario.CalendarioDtos.AsignacionResponse;
import cl.turnojusto.turnos.calendario.CalendarioDtos.CalendarioResponse;
import cl.turnojusto.turnos.calendario.CalendarioDtos.HistorialResponse;
import cl.turnojusto.turnos.calendario.CalendarioDtos.MiTurnoResponse;
import cl.turnojusto.turnos.calendario.CalendarioDtos.PublicacionRequest;
import cl.turnojusto.turnos.calendario.CalendarioDtos.PublicacionResponse;
import cl.turnojusto.turnos.calendario.CalendarioDtos.TurnoPublicadoResponse;
import cl.turnojusto.turnos.comun.ConflictoException;
import cl.turnojusto.turnos.comun.RecursoNoEncontradoException;
import cl.turnojusto.turnos.comun.ReglaNegocioException;
import cl.turnojusto.turnos.configuracion.CatalogoTurnos;
import cl.turnojusto.turnos.configuracion.ConfigTurno;
import cl.turnojusto.turnos.configuracion.ConfigTurnoRepository;
import cl.turnojusto.turnos.integracion.ConsultaEmpleados;
import cl.turnojusto.turnos.integracion.ConsultaOrganizacion.Equipo;
import cl.turnojusto.turnos.integracion.ConsultaOrganizacion;
import cl.turnojusto.turnos.notificacion.Destinatarios;
import cl.turnojusto.turnos.outbox.RegistroEventos;
import cl.turnojusto.turnos.seguridad.ContextoUsuario;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Calendarios publicados (F8 y F9). ms-asignacion publica aquí la propuesta ajustada por el
 * coordinador; cada publicación crea una versión nueva del mes, deja la anterior como
 * REEMPLAZADA, registra el historial (publicación y cada cambio manual, CP-07) y guarda el
 * evento {@code TurnoPublicado} en el outbox, todo en una sola transacción.
 */
@Service
public class CalendarioService {

    private static final java.time.ZoneId ZONA = java.time.ZoneId.of("America/Santiago");

    private final CalendarioRepository calendarios;
    private final AsignacionTurnoRepository asignaciones;
    private final HistorialCambioRepository historial;
    private final ConfigTurnoRepository configuraciones;
    private final ConsultaOrganizacion organizacion;
    private final ConsultaEmpleados empleados;
    private final RegistroEventos eventos;
    private final JsonMapper json;
    private final Destinatarios destinatarios;
    private final CatalogoTurnos catalogo;

    public CalendarioService(CalendarioRepository calendarios, AsignacionTurnoRepository asignaciones,
                             HistorialCambioRepository historial, ConfigTurnoRepository configuraciones,
                             ConsultaOrganizacion organizacion, ConsultaEmpleados empleados, RegistroEventos eventos,
                             JsonMapper json, CatalogoTurnos catalogo) {
        this.catalogo = catalogo;
        this.calendarios = calendarios;
        this.asignaciones = asignaciones;
        this.historial = historial;
        this.configuraciones = configuraciones;
        this.organizacion = organizacion;
        this.empleados = empleados;
        this.eventos = eventos;
        this.json = json;
        this.destinatarios = new Destinatarios(empleados);
    }

    @Transactional
    public PublicacionResponse publicar(ContextoUsuario ctx, PublicacionRequest req) {
        Equipo equipo = organizacion.equipo(req.equipoId());
        if (!ctx.esAdministrador() && !Objects.equals(equipo.sucursalId(), ctx.sucursalId())) {
            throw new RecursoNoEncontradoException("El equipo no existe");
        }
        validar(ctx, req, equipo);

        calendarios.findByEmpresaIdAndEquipoIdAndAnioAndMesAndEstado(ctx.empresaId(), req.equipoId(), req.anio(),
                req.mes(), Calendario.PUBLICADO).ifPresent(anterior -> {
                    anterior.reemplazar();
                    anterior.auditar(ctx.oid());
                    calendarios.saveAndFlush(anterior);
                });
        int version = calendarios.ultimaVersion(req.equipoId(), req.anio(), req.mes()) + 1;
        Calendario c = new Calendario(ctx.empresaId(), equipo.sucursalId(), req.equipoId(), req.anio(), req.mes(),
                version, req.propuestaId(), ctx.oid());
        c.auditar(ctx.oid());
        Map<AsignacionTurno, AsignacionRequest> origen = new LinkedHashMap<>();
        for (AsignacionRequest a : req.asignaciones()) {
            AsignacionTurno at = new AsignacionTurno(ctx.empresaId(), equipo.sucursalId(), a.configTurnoId(), a.fecha(),
                    a.empleadoId(), Boolean.TRUE.equals(a.esExcepcion()), a.motivoExcepcion());
            at.auditar(ctx.oid());
            c.agregar(at);
            origen.put(at, a);
        }
        Calendario guardado = calendarios.saveAndFlush(c);

        historial.save(new HistorialCambio(guardado, null, "PUBLICACION", null, json.writeValueAsString(Map.of(
                "version", version, "propuestaId", Optional.ofNullable(req.propuestaId()).orElse(0L),
                "asignaciones", req.asignaciones().size())), ctx.oid()));
        origen.forEach((at, a) -> {
            if (a.empleadoOriginalId() != null && !a.empleadoOriginalId().equals(a.empleadoId())) {
                historial.save(new HistorialCambio(guardado, at.getId(), "EDICION",
                        json.writeValueAsString(Map.of("empleadoId", a.empleadoOriginalId(), "origen", "algoritmo")),
                        json.writeValueAsString(Map.of("empleadoId", a.empleadoId(), "origen", "coordinador")),
                        ctx.oid()));
            }
        });

        Map<String, Object> evento = new LinkedHashMap<>();
        evento.put("calendarioId", guardado.getId());
        evento.put("empresaId", ctx.empresaId());
        evento.put("sucursalId", equipo.sucursalId());
        evento.put("equipoId", req.equipoId());
        evento.put("anio", req.anio());
        evento.put("mes", req.mes());
        evento.put("version", version);
        evento.put("asignaciones", req.asignaciones().stream().map(a -> Map.of("configTurnoId", a.configTurnoId(),
                "fecha", a.fecha().toString(), "empleadoId", a.empleadoId())).toList());
        // Para el aviso por correo (F11): nombre del equipo, horario de cada turno tipo y a quién avisar.
        evento.put("equipo", equipo.nombre());
        Map<String, Object> turnos = new LinkedHashMap<>();
        configuraciones.findAllById(req.asignaciones().stream().map(AsignacionRequest::configTurnoId)
                .collect(Collectors.toSet())).forEach(t -> turnos.put(String.valueOf(t.getId()),
                Map.of("nombre", t.getNombre(), "horaInicio", t.getHoraInicio(), "horaFin", t.getHoraFin())));
        evento.put("turnos", turnos);
        Destinatarios.Pedido pedido = Destinatarios.pedido();
        req.asignaciones().forEach(a -> pedido.persona(a.empleadoId(), "ASIGNADO"));
        evento.put("destinatarios", destinatarios.resolver(pedido));
        eventos.registrar(ctx.empresaId(), "TurnoPublicado", guardado.getId(), evento);
        return new PublicacionResponse(guardado.getId(), version);
    }

    /**
     * Asigna un turno liberado (por traslado o desactivación) a otra persona del equipo. Solo el
     * coordinador de la sucursal o el administrador, en un turno que aún no ocurre (CP-09).
     */
    @Transactional
    public AsignacionResponse reasignar(ContextoUsuario ctx, Long asignacionId, Long empleadoId) {
        AsignacionTurno a = asignaciones.findById(asignacionId)
                .filter(x -> Objects.equals(x.getEmpresaId(), ctx.empresaId()))
                .filter(x -> ctx.esAdministrador() || Objects.equals(x.getSucursalId(), ctx.sucursalId()))
                .orElseThrow(() -> new RecursoNoEncontradoException("El turno no existe"));
        if (!"LIBERADO".equals(a.getEstado())) {
            throw new ConflictoException("El turno no está liberado: ya tiene una persona asignada");
        }
        if (a.getFecha().isBefore(LocalDate.now(ZONA))) {
            throw new ReglaNegocioException("No se puede reasignar un turno que ya pasó");
        }
        if (!empleados.integrantes(a.getCalendario().getEquipoId()).contains(empleadoId)) {
            throw new ReglaNegocioException("La persona elegida no pertenece al equipo del turno");
        }
        ConfigTurno tipo = configuraciones.findById(a.getConfigTurnoId()).orElse(null);
        for (AsignacionTurno otro : asignaciones.publicadosDe(ctx.empresaId(), empleadoId, a.getFecha(), a.getFecha())) {
            if (!Objects.equals(otro.cubiertoPor(), empleadoId) || "LIBERADO".equals(otro.getEstado())) {
                continue;
            }
            ConfigTurno t = configuraciones.findById(otro.getConfigTurnoId()).orElse(null);
            if (t != null && tipo != null && t.getHoraInicio().compareTo(tipo.getHoraFin()) < 0
                    && tipo.getHoraInicio().compareTo(t.getHoraFin()) < 0) {
                throw new ConflictoException("Esa persona ya tiene el turno «" + t.getNombre() + "» que se cruza ese día");
            }
        }
        a.reasignarA(empleadoId);
        a.auditar(ctx.oid());
        asignaciones.save(a);
        historial.save(new HistorialCambio(a.getCalendario(), a.getId(), "REASIGNACION", null,
                json.writeValueAsString(Map.of("empleadoId", empleadoId)), ctx.oid()));

        Map<String, Object> evento = new LinkedHashMap<>();
        evento.put("asignacionId", a.getId());
        evento.put("calendarioId", a.getCalendario().getId());
        evento.put("fecha", a.getFecha().toString());
        evento.put("empleadoId", empleadoId);
        if (tipo != null) {
            evento.put("turno", tipo.getNombre());
            evento.put("horaInicio", tipo.getHoraInicio());
            evento.put("horaFin", tipo.getHoraFin());
        }
        evento.put("destinatarios", destinatarios.resolver(Destinatarios.pedido().persona(empleadoId, "ASIGNADO")));
        eventos.registrar(ctx.empresaId(), "TurnoReasignado", a.getId(), evento);
        return new AsignacionResponse(a.getId(), a.getConfigTurnoId(), tipo == null ? "Turno" : tipo.getNombre(),
                tipo == null ? null : tipo.getHoraInicio(), tipo == null ? null : tipo.getHoraFin(), a.getFecha(),
                a.getEmpleadoId(), a.getEmpleadoEfectivoId(), a.getEstado(), Boolean.TRUE.equals(a.getEsExcepcion()),
                a.getMotivoExcepcion());
    }

    /** Calendario publicado de un equipo y mes, si existe. */
    @Transactional(readOnly = true)
    public Optional<CalendarioResponse> publicado(ContextoUsuario ctx, Long equipoId, int anio, int mes) {
        // O-5: calendario y asignaciones en una sola consulta (antes eran dos viajes a la base de datos)
        return calendarios.publicadoConAsignaciones(ctx.empresaId(), equipoId, anio, mes)
                .filter(c -> visible(ctx, c))
                .map(c -> aRespuesta(c, turnos(ctx, c)));
    }

    @Transactional(readOnly = true)
    public List<HistorialResponse> historial(ContextoUsuario ctx, Long equipoId, int anio, int mes) {
        List<Calendario> versiones = calendarios.findByEmpresaIdAndEquipoIdAndAnioAndMesOrderByNumeroVersionDesc(
                ctx.empresaId(), equipoId, anio, mes).stream().filter(c -> visible(ctx, c)).toList();
        if (versiones.isEmpty()) {
            return List.of();
        }
        return historial.findByCalendarioIdInOrderByRealizadoEnDescIdDesc(versiones.stream().map(Calendario::getId).toList())
                .stream().map(h -> new HistorialResponse(h.getId(), h.getCalendarioId(), h.getAsignacionTurnoId(),
                        h.getTipoCambio(), h.getValorAnterior(), h.getValorNuevo(), h.getRealizadoPor(),
                        h.getRealizadoEn())).toList();
    }

    /** Turnos publicados del usuario en un mes (F9 · Mis turnos). */
    @Transactional(readOnly = true)
    public List<MiTurnoResponse> misTurnos(ContextoUsuario ctx, int anio, int mes) {
        YearMonth periodo = YearMonth.of(anio, mes);
        List<AsignacionTurno> lista = asignaciones.publicadosDe(ctx.empresaId(), ctx.empleadoId(), periodo.atDay(1),
                periodo.atEndOfMonth());
        // O-4: la configuración de turnos sale de la caché por equipo (un viaje menos a la base de datos)
        Map<Long, ConfigTurno> tipos = catalogo.porId(ctx.empresaId(),
                lista.stream().map(a -> a.getCalendario().getEquipoId()).collect(Collectors.toSet()));
        return lista.stream().filter(a -> !"LIBERADO".equals(a.getEstado()))
                .filter(a -> a.getEmpleadoEfectivoId() == null
                        || a.getEmpleadoEfectivoId().equals(ctx.empleadoId()))
                .map(a -> {
                    ConfigTurno t = tipos.get(a.getConfigTurnoId());
                    return new MiTurnoResponse(a.getId(), a.getFecha(), t == null ? "Turno" : t.getNombre(),
                            t == null ? null : t.getHoraInicio(), t == null ? null : t.getHoraFin(),
                            a.getCalendario().getEquipoId(), a.getCalendario().getSucursalId(), a.getEstado(),
                            !a.getEmpleadoId().equals(ctx.empleadoId()));
                }).toList();
    }

    /**
     * Turnos publicados de un rango de meses (F11). El Administrador ve la empresa; el
     * Coordinador, su sucursal.
     */
    @Transactional(readOnly = true)
    public List<TurnoPublicadoResponse> publicadosEntre(ContextoUsuario ctx, YearMonth desde, YearMonth hasta) {
        if (hasta.isBefore(desde) || desde.plusMonths(24).isBefore(hasta)) {
            throw new ReglaNegocioException("El rango debe ir de un mes a otro posterior, con un máximo de 24 meses");
        }
        return asignaciones.publicadasEntre(ctx.empresaId(), desde.atDay(1), hasta.atEndOfMonth()).stream()
                .filter(a -> visible(ctx, a.getCalendario()))
                .filter(a -> !"LIBERADO".equals(a.getEstado()))
                .map(a -> new TurnoPublicadoResponse(a.getId(), a.getCalendario().getId(),
                        a.getCalendario().getPropuestaId(), a.getCalendario().getEquipoId(), a.getSucursalId(),
                        a.getFecha(), a.getConfigTurnoId(), a.getEmpleadoId(), a.cubiertoPor(), a.getEstado(),
                        Boolean.TRUE.equals(a.getEsExcepcion())))
                .toList();
    }

    private void validar(ContextoUsuario ctx, PublicacionRequest req, Equipo equipo) {
        YearMonth periodo = YearMonth.of(req.anio(), req.mes());
        Map<Long, ConfigTurno> tipos = configuraciones
                .findByEmpresaIdAndEquipoIdOrderByDiaSemanaAscHoraInicioAsc(ctx.empresaId(), equipo.id()).stream()
                .collect(Collectors.toMap(ConfigTurno::getId, Function.identity()));
        Set<Long> integrantes = empleados.integrantes(equipo.id());
        Set<String> vistos = new HashSet<>();
        List<String> errores = new ArrayList<>();
        for (AsignacionRequest a : req.asignaciones()) {
            ConfigTurno t = tipos.get(a.configTurnoId());
            if (t == null) {
                errores.add("el turno " + a.configTurnoId() + " no es del equipo");
            } else if (!YearMonth.from(a.fecha()).equals(periodo)
                    || a.fecha().getDayOfWeek() != DayOfWeek.of(t.getDiaSemana())) {
                errores.add("el " + a.fecha() + " no corresponde al turno " + t.getNombre());
            }
            if (!integrantes.contains(a.empleadoId())) {
                errores.add("la persona " + a.empleadoId() + " no pertenece al equipo");
            }
            if (!vistos.add(a.configTurnoId() + "|" + a.fecha() + "|" + a.empleadoId())) {
                errores.add("la persona " + a.empleadoId() + " está dos veces en el turno del " + a.fecha());
            }
        }
        if (!errores.isEmpty()) {
            throw new ReglaNegocioException("No se puede publicar: " + String.join("; ", errores.stream().limit(3).toList()));
        }
    }

    private Map<Long, ConfigTurno> turnos(ContextoUsuario ctx, Calendario c) {
        return catalogo.delEquipo(ctx.empresaId(), c.getEquipoId())
                .stream().collect(Collectors.toMap(ConfigTurno::getId, Function.identity()));
    }

    private static CalendarioResponse aRespuesta(Calendario c, Map<Long, ConfigTurno> tipos) {
        return new CalendarioResponse(c.getId(), c.getEquipoId(), c.getSucursalId(), c.getAnio(), c.getMes(),
                c.getNumeroVersion(), c.getEstado(), c.getPropuestaId(), c.getPublicadoEn(),
                c.getAsignaciones().stream().map(a -> {
                    ConfigTurno t = tipos.get(a.getConfigTurnoId());
                    return new AsignacionResponse(a.getId(), a.getConfigTurnoId(), t == null ? "Turno" : t.getNombre(),
                            t == null ? null : t.getHoraInicio(), t == null ? null : t.getHoraFin(), a.getFecha(),
                            a.getEmpleadoId(), a.getEmpleadoEfectivoId(), a.getEstado(), a.getEsExcepcion(),
                            a.getMotivoExcepcion());
                }).toList());
    }

    /** Administrador: toda la empresa. Coordinador: su sucursal. Empleado: su equipo. */
    private static boolean visible(ContextoUsuario ctx, Calendario c) {
        if (ctx.esAdministrador()) {
            return true;
        }
        if (ctx.esCoordinador()) {
            return Objects.equals(c.getSucursalId(), ctx.sucursalId());
        }
        return Objects.equals(c.getEquipoId(), ctx.equipoId());
    }
}
