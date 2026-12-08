package cl.turnojusto.turnos.reemplazo;

import cl.turnojusto.turnos.calendario.AsignacionTurno;
import cl.turnojusto.turnos.calendario.AsignacionTurnoRepository;
import cl.turnojusto.turnos.calendario.Calendario;
import cl.turnojusto.turnos.calendario.HistorialCambio;
import cl.turnojusto.turnos.calendario.HistorialCambioRepository;
import cl.turnojusto.turnos.comun.ConflictoException;
import cl.turnojusto.turnos.comun.RecursoNoEncontradoException;
import cl.turnojusto.turnos.comun.ReglaNegocioException;
import cl.turnojusto.turnos.configuracion.ConfigTurno;
import cl.turnojusto.turnos.configuracion.ConfigTurnoRepository;
import cl.turnojusto.turnos.integracion.ConsultaEmpleados;
import cl.turnojusto.turnos.integracion.ConsultaEmpleados.Persona;
import cl.turnojusto.turnos.notificacion.Destinatarios;
import cl.turnojusto.turnos.outbox.RegistroEventos;
import cl.turnojusto.turnos.reemplazo.Reemplazo.Lado;
import cl.turnojusto.turnos.reemplazo.ReemplazoDtos.AprobadoResponse;
import cl.turnojusto.turnos.reemplazo.ReemplazoDtos.DecisionRequest;
import cl.turnojusto.turnos.reemplazo.ReemplazoDtos.ReemplazoResponse;
import cl.turnojusto.turnos.reemplazo.ReemplazoDtos.SolicitudRequest;
import cl.turnojusto.turnos.seguridad.ContextoUsuario;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.YearMonth;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reemplazos de turnos con doble aprobación (F10).
 *
 * <ul>
 *   <li>Una persona pide que un compañero (de su sucursal o de otra) cubra uno de sus turnos
 *       publicados que aún no empieza.</li>
 *   <li>Reemplazo <b>interno</b>: lo aprueba el coordinador de la sucursal del turno (destino).</li>
 *   <li>Reemplazo <b>entre sucursales</b>: además lo autoriza el coordinador de la sucursal del
 *       reemplazante (origen), en cualquier orden. Con una sola aprobación queda
 *       {@code APROBACION_PARCIAL} y el turno sigue con el solicitante.</li>
 *   <li>Solo al quedar {@code APROBADO} cambia la asignación (persona efectiva y estado
 *       {@code REEMPLAZADO}), se registra el historial y se publica {@code ReemplazoAprobado},
 *       todo en la misma transacción.</li>
 *   <li>Si el turno empieza sin todas las aprobaciones, un proceso programado lo deja
 *       {@code VENCIDO}.</li>
 * </ul>
 */
@Service
public class ReemplazoService {

    private static final Logger LOG = LoggerFactory.getLogger(ReemplazoService.class);
    static final ZoneId ZONA = ZoneId.of("America/Santiago");
    private static final List<String> ABIERTOS = List.of(Reemplazo.SOLICITADO, Reemplazo.APROBACION_PARCIAL);

    private final ReemplazoRepository reemplazos;
    private final AsignacionTurnoRepository asignaciones;
    private final ConfigTurnoRepository configuraciones;
    private final HistorialCambioRepository historial;
    private final ConsultaEmpleados empleados;
    private final RegistroEventos eventos;
    private final JsonMapper json;
    private final Clock reloj;
    private final Destinatarios destinatarios;

    @Autowired
    public ReemplazoService(ReemplazoRepository reemplazos, AsignacionTurnoRepository asignaciones,
                            ConfigTurnoRepository configuraciones, HistorialCambioRepository historial,
                            ConsultaEmpleados empleados, RegistroEventos eventos, JsonMapper json) {
        this(reemplazos, asignaciones, configuraciones, historial, empleados, eventos, json, Clock.system(ZONA));
    }

    /** Para pruebas: permite fijar la hora actual. */
    ReemplazoService(ReemplazoRepository reemplazos, AsignacionTurnoRepository asignaciones,
                     ConfigTurnoRepository configuraciones, HistorialCambioRepository historial,
                     ConsultaEmpleados empleados, RegistroEventos eventos, JsonMapper json, Clock reloj) {
        this.reemplazos = reemplazos;
        this.asignaciones = asignaciones;
        this.configuraciones = configuraciones;
        this.historial = historial;
        this.empleados = empleados;
        this.eventos = eventos;
        this.json = json;
        this.reloj = reloj;
        this.destinatarios = new Destinatarios(empleados);
    }

    // ------------------------------------------------------------------ solicitar

    @Transactional
    public ReemplazoResponse solicitar(ContextoUsuario ctx, SolicitudRequest req) {
        AsignacionTurno a = asignaciones.findById(req.asignacionId())
                .filter(x -> Objects.equals(x.getEmpresaId(), ctx.empresaId()))
                .orElseThrow(() -> new RecursoNoEncontradoException("El turno no existe"));
        boolean titular = Objects.equals(a.getEmpleadoId(), ctx.empleadoId());
        boolean gestiona = ctx.esAdministrador()
                || (ctx.esCoordinador() && Objects.equals(a.getSucursalId(), ctx.sucursalId()));
        if (!titular && !gestiona) {
            throw new RecursoNoEncontradoException("El turno no existe");
        }
        if (!Calendario.PUBLICADO.equals(a.getCalendario().getEstado())) {
            throw new ReglaNegocioException("Ese turno es de una versión del calendario que ya no está vigente");
        }
        if (!"ASIGNADO".equals(a.getEstado()) || a.getEmpleadoEfectivoId() != null) {
            throw new ReglaNegocioException("Ese turno ya fue reemplazado");
        }
        ConfigTurno tipo = configuraciones.findById(a.getConfigTurnoId())
                .orElseThrow(() -> new RecursoNoEncontradoException("El turno no existe"));
        if (!inicio(a.getFecha(), tipo).isAfter(ahora().toLocalDateTime())) {
            throw new ReglaNegocioException("Solo se puede pedir reemplazo de un turno que aún no empieza");
        }
        if (reemplazos.existsByAsignacionTurnoIdAndEstadoIn(a.getId(), ABIERTOS)) {
            throw new ConflictoException("Ya hay una solicitud de reemplazo abierta para ese turno");
        }
        Persona reemplazante = empleados.directorio().stream()
                .filter(p -> p.id().equals(req.reemplazanteId())).findFirst()
                .orElseThrow(() -> new ReglaNegocioException("La persona elegida no está activa en la empresa"));
        if (reemplazante.id().equals(a.getEmpleadoId())) {
            throw new ReglaNegocioException("Elige a otra persona: no puedes reemplazarte a ti mismo");
        }
        validarDisponible(reemplazante.id(), a.getFecha());
        validarSinChoque(ctx, reemplazante.id(), a.getFecha(), tipo);

        Reemplazo r = new Reemplazo(ctx.empresaId(), a.getSucursalId(), a.getId(), a.getEmpleadoId(),
                reemplazante.id(), reemplazante.sucursalId(), req.motivo().strip());
        r.auditar(ctx.oid());
        Reemplazo guardado = reemplazos.saveAndFlush(r);
        eventos.registrar(ctx.empresaId(), "ReemplazoSolicitado", guardado.getId(), datosEvento(guardado, a, true));
        return aRespuesta(ctx, guardado, a, tipo);
    }

    /** CP-30: no se acepta a quien registró que no puede cubrir turnos ese día (cualquier tipo de restricción). */
    private void validarDisponible(Long reemplazanteId, LocalDate fecha) {
        if (empleados.noDisponibles(fecha).contains(reemplazanteId)) {
            throw new ReglaNegocioException("Reemplazante no disponible: registró que no puede cubrir turnos ese día");
        }
    }

    /** El reemplazante no puede tener otro turno publicado que se cruce ese día. */
    private void validarSinChoque(ContextoUsuario ctx, Long reemplazanteId, LocalDate fecha, ConfigTurno tipo) {
        List<AsignacionTurno> suyos = asignaciones.publicadosDe(ctx.empresaId(), reemplazanteId, fecha, fecha).stream()
                .filter(x -> Objects.equals(x.cubiertoPor(), reemplazanteId)).toList();
        if (suyos.isEmpty()) {
            return;
        }
        Map<Long, ConfigTurno> tipos = configuraciones.findAllById(
                        suyos.stream().map(AsignacionTurno::getConfigTurnoId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(ConfigTurno::getId, Function.identity()));
        for (AsignacionTurno otro : suyos) {
            ConfigTurno t = tipos.get(otro.getConfigTurnoId());
            if (t != null && t.getHoraInicio().compareTo(tipo.getHoraFin()) < 0
                    && tipo.getHoraInicio().compareTo(t.getHoraFin()) < 0) {
                throw new ConflictoException("Esa persona ya tiene el turno «" + t.getNombre() + "» que se cruza ese día");
            }
        }
    }

    // ------------------------------------------------------------------ decidir y cancelar

    @Transactional
    public ReemplazoResponse decidir(ContextoUsuario ctx, Long id, boolean aprueba, DecisionRequest req) {
        Reemplazo r = cargar(ctx, id);
        if (req != null && req.version() != null && !req.version().equals(r.getVersion())) {
            throw new ConflictoException("Otra persona decidió esta solicitud recién; actualiza la bandeja");
        }
        AsignacionTurno a = asignacion(r);
        ConfigTurno tipo = configuraciones.findById(a.getConfigTurnoId()).orElse(null);
        if (tipo != null && !inicio(a.getFecha(), tipo).isAfter(ahora().toLocalDateTime())) {
            r.vencer();
            r.auditar(ctx.oid());
            reemplazos.save(r);
            eventos.registrar(r.getEmpresaId(), "ReemplazoVencido", r.getId(), datosEvento(r, a, false));
            throw new ReglaNegocioException("El turno ya empezó: la solicitud quedó vencida");
        }
        Lado lado = ladoQuePuede(ctx, r, req == null ? null : req.lado());
        if (lado == null) {
            throw new ReglaNegocioException("No te corresponde decidir esta solicitud o ya la decidiste");
        }
        if (aprueba) {
            // La disponibilidad pudo cambiar después de la solicitud: se vuelve a revisar al aprobar (CP-30).
            validarDisponible(r.getReemplazanteId(), a.getFecha());
        }
        boolean aprobado = r.decidir(lado, aprueba, req == null ? null : req.comentario(), ctx.empleadoId(),
                ctx.oid(), ahora());
        r.auditar(ctx.oid());
        Reemplazo guardado = reemplazos.saveAndFlush(r);

        Map<String, Object> datos = datosEvento(guardado, a, false);
        datos.put("lado", lado.name());
        if (aprobado) {
            a.cubrirCon(guardado.getReemplazanteId());
            a.auditar(ctx.oid());
            asignaciones.save(a);
            historial.save(new HistorialCambio(a.getCalendario(), a.getId(), "REEMPLAZO",
                    json.writeValueAsString(Map.of("empleadoId", guardado.getSolicitanteId())),
                    json.writeValueAsString(Map.of("empleadoId", guardado.getReemplazanteId(),
                            "reemplazoId", guardado.getId(), "tipo", guardado.getTipo())), ctx.oid()));
            eventos.registrar(r.getEmpresaId(), "ReemplazoAprobado", guardado.getId(), datos);
        } else if (Reemplazo.RECHAZADO.equals(guardado.getEstado())) {
            eventos.registrar(r.getEmpresaId(), "ReemplazoRechazado", guardado.getId(), datos);
        } else {
            eventos.registrar(r.getEmpresaId(), "ReemplazoAprobacionParcial", guardado.getId(), datos);
        }
        return aRespuesta(ctx, guardado, a, tipo);
    }

    @Transactional
    public ReemplazoResponse cancelar(ContextoUsuario ctx, Long id) {
        Reemplazo r = cargar(ctx, id);
        if (!Objects.equals(r.getSolicitanteId(), ctx.empleadoId()) && !ctx.esAdministrador()) {
            throw new ReglaNegocioException("Solo quien pidió el reemplazo puede cancelarlo");
        }
        r.cancelar();
        r.auditar(ctx.oid());
        Reemplazo guardado = reemplazos.saveAndFlush(r);
        AsignacionTurno a = asignacion(guardado);
        eventos.registrar(r.getEmpresaId(), "ReemplazoCancelado", guardado.getId(), datosEvento(guardado, a, false));
        return aRespuesta(ctx, guardado, a, configuraciones.findById(a.getConfigTurnoId()).orElse(null));
    }

    /**
     * Cierra como VENCIDO toda solicitud abierta cuyo turno ya empezó. Corre cada 10 minutos; el
     * turno queda con el solicitante.
     */
    @Scheduled(fixedDelayString = "${tj.reemplazos.vencimiento-ms:600000}", initialDelay = 60000)
    @Transactional
    public int vencerPendientes() {
        List<Reemplazo> abiertos = reemplazos.findByEstadoIn(ABIERTOS);
        if (abiertos.isEmpty()) {
            return 0;
        }
        Map<Long, AsignacionTurno> porId = asignaciones.findAllById(
                        abiertos.stream().map(Reemplazo::getAsignacionTurnoId).toList()).stream()
                .collect(Collectors.toMap(AsignacionTurno::getId, Function.identity()));
        Map<Long, ConfigTurno> tipos = configuraciones.findAllById(porId.values().stream()
                        .map(AsignacionTurno::getConfigTurnoId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(ConfigTurno::getId, Function.identity()));
        LocalDateTime ya = ahora().toLocalDateTime();
        int vencidos = 0;
        for (Reemplazo r : abiertos) {
            AsignacionTurno a = porId.get(r.getAsignacionTurnoId());
            ConfigTurno t = a == null ? null : tipos.get(a.getConfigTurnoId());
            if (a != null && t != null && !inicio(a.getFecha(), t).isAfter(ya)) {
                r.vencer();
                r.auditar("sistema");
                reemplazos.save(r);
                eventos.registrar(r.getEmpresaId(), "ReemplazoVencido", r.getId(), datosEvento(r, a, false));
                vencidos++;
            }
        }
        if (vencidos > 0) {
            LOG.info("{} solicitudes de reemplazo vencidas", vencidos);
        }
        return vencidos;
    }

    // ------------------------------------------------------------------ consultas

    /**
     * Solicitudes visibles para el usuario.
     *
     * @param bandeja si es {@code true}, solo las que el usuario puede decidir ahora
     */
    @Transactional(readOnly = true)
    public List<ReemplazoResponse> listar(ContextoUsuario ctx, boolean bandeja, String estado) {
        List<Reemplazo> visibles = reemplazos.findTop300ByEmpresaIdOrderByIdDesc(ctx.empresaId()).stream()
                .filter(r -> visible(ctx, r))
                .filter(r -> estado == null || estado.isBlank() || estado.equalsIgnoreCase(r.getEstado()))
                .filter(r -> !bandeja || ladoQuePuede(ctx, r, null) != null)
                .toList();
        return responder(ctx, visibles);
    }

    @Transactional(readOnly = true)
    public ReemplazoResponse obtener(ContextoUsuario ctx, Long id) {
        Reemplazo r = cargar(ctx, id);
        AsignacionTurno a = asignacion(r);
        return aRespuesta(ctx, r, a, configuraciones.findById(a.getConfigTurnoId()).orElse(null));
    }

    /** Reemplazos aprobados de un período, para el reporte de equidad (ms-reportes). */
    @Transactional(readOnly = true)
    public List<AprobadoResponse> aprobados(ContextoUsuario ctx, YearMonth desde, YearMonth hasta) {
        List<AsignacionTurno> delPeriodo = asignaciones.reemplazadasEntre(ctx.empresaId(), desde.atDay(1),
                hasta.atEndOfMonth());
        if (delPeriodo.isEmpty()) {
            return List.of();
        }
        return reemplazos.findByEmpresaIdAndAsignacionTurnoIdIn(ctx.empresaId(),
                        delPeriodo.stream().map(AsignacionTurno::getId).toList()).stream()
                .filter(r -> Reemplazo.APROBADO.equals(r.getEstado()))
                .filter(r -> ctx.esAdministrador() || Objects.equals(r.getSucursalId(), ctx.sucursalId())
                        || Objects.equals(r.getSucursalReemplazanteId(), ctx.sucursalId()))
                .map(r -> new AprobadoResponse(r.getAsignacionTurnoId(), r.getSolicitanteId(), r.getReemplazanteId(),
                        r.getTipo(), r.getSucursalId(), r.getSucursalReemplazanteId()))
                .toList();
    }

    // ------------------------------------------------------------------ reglas de acceso

    /**
     * Administrador: toda la empresa. Coordinador: las de su sucursal como destino u origen.
     * Empleado: las que pidió o en las que lo proponen como reemplazante.
     */
    static boolean visible(ContextoUsuario ctx, Reemplazo r) {
        if (ctx.esAdministrador()) {
            return true;
        }
        boolean participa = Objects.equals(r.getSolicitanteId(), ctx.empleadoId())
                || Objects.equals(r.getReemplazanteId(), ctx.empleadoId());
        if (ctx.esCoordinador()) {
            return participa || Objects.equals(r.getSucursalId(), ctx.sucursalId())
                    || Objects.equals(r.getSucursalReemplazanteId(), ctx.sucursalId());
        }
        return participa;
    }

    /**
     * Lado que el usuario puede decidir ahora: el coordinador de la sucursal correspondiente (o el
     * Administrador), que no participe en el reemplazo ni haya decidido ya el otro lado.
     */
    static Lado ladoQuePuede(ContextoUsuario ctx, Reemplazo r, Lado preferido) {
        if (!(ctx.esAdministrador() || ctx.esCoordinador()) || !r.abierto()
                || Objects.equals(ctx.empleadoId(), r.getSolicitanteId())
                || Objects.equals(ctx.empleadoId(), r.getReemplazanteId())) {
            return null;
        }
        List<Lado> orden = preferido == null ? List.of(Lado.DESTINO, Lado.ORIGEN) : List.of(preferido);
        for (Lado lado : orden) {
            Long yaDecidio = lado == Lado.DESTINO ? r.getOrigenCoordinadorId() : r.getDestinoCoordinadorId();
            boolean suSucursal = ctx.esAdministrador() || Objects.equals(r.sucursalDe(lado), ctx.sucursalId());
            if (r.pendiente(lado) && suSucursal && !Objects.equals(yaDecidio, ctx.empleadoId())) {
                return lado;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ apoyo

    private Reemplazo cargar(ContextoUsuario ctx, Long id) {
        return reemplazos.findById(id)
                .filter(r -> Objects.equals(r.getEmpresaId(), ctx.empresaId()) && visible(ctx, r))
                .orElseThrow(() -> new RecursoNoEncontradoException("La solicitud no existe"));
    }

    private AsignacionTurno asignacion(Reemplazo r) {
        return asignaciones.findById(r.getAsignacionTurnoId())
                .orElseThrow(() -> new RecursoNoEncontradoException("El turno no existe"));
    }

    private OffsetDateTime ahora() {
        return OffsetDateTime.now(reloj);
    }

    private static LocalDateTime inicio(LocalDate fecha, ConfigTurno t) {
        return LocalDateTime.of(fecha, LocalTime.parse(t.getHoraInicio()));
    }

    private List<ReemplazoResponse> responder(ContextoUsuario ctx, Collection<Reemplazo> lista) {
        if (lista.isEmpty()) {
            return List.of();
        }
        Map<Long, AsignacionTurno> porId = asignaciones.findAllById(
                        lista.stream().map(Reemplazo::getAsignacionTurnoId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(AsignacionTurno::getId, Function.identity()));
        Set<Long> tiposId = porId.values().stream().map(AsignacionTurno::getConfigTurnoId).collect(Collectors.toSet());
        Map<Long, ConfigTurno> tipos = configuraciones.findAllById(tiposId).stream()
                .collect(Collectors.toMap(ConfigTurno::getId, Function.identity()));
        return lista.stream().map(r -> {
            AsignacionTurno a = porId.get(r.getAsignacionTurnoId());
            return aRespuesta(ctx, r, a, a == null ? null : tipos.get(a.getConfigTurnoId()));
        }).toList();
    }

    private ReemplazoResponse aRespuesta(ContextoUsuario ctx, Reemplazo r, AsignacionTurno a, ConfigTurno t) {
        boolean puedoCancelar = r.abierto()
                && (Objects.equals(r.getSolicitanteId(), ctx.empleadoId()) || ctx.esAdministrador());
        return new ReemplazoResponse(r.getId(), r.getEstado(), r.getTipo(), r.getMotivo(), r.getAsignacionTurnoId(),
                a == null ? null : a.getFecha(), t == null ? "Turno" : t.getNombre(),
                t == null ? null : t.getHoraInicio(), t == null ? null : t.getHoraFin(),
                a == null || a.getCalendario() == null ? null : a.getCalendario().getEquipoId(),
                r.getSucursalId(), r.getSolicitanteId(), r.getReemplazanteId(), r.getSucursalReemplazanteId(),
                r.getDecisionDestino(), r.getDestinoCoordinadorId(), r.getDestinoDecididoEn(), r.getDestinoComentario(),
                r.getDecisionOrigen(), r.getOrigenCoordinadorId(), r.getOrigenDecididoEn(), r.getOrigenComentario(),
                r.getCreadoEn(), r.getVersion(), ladoQuePuede(ctx, r, null), puedoCancelar);
    }

    /**
     * Carga del evento: datos de la solicitud, del turno y los destinatarios del aviso por correo
     * (F11). Al solicitar se avisa además a los coordinadores que deben decidir.
     */
    private Map<String, Object> datosEvento(Reemplazo r, AsignacionTurno a, boolean avisarCoordinadores) {
        Map<String, Object> datos = datosBase(r, a);
        if (a != null) {
            configuraciones.findById(a.getConfigTurnoId()).ifPresent(t -> {
                datos.put("turno", t.getNombre());
                datos.put("horaInicio", t.getHoraInicio());
                datos.put("horaFin", t.getHoraFin());
            });
        }
        datos.put("motivoSolicitud", r.getMotivo());
        String comentario = r.getDestinoComentario() != null ? r.getDestinoComentario() : r.getOrigenComentario();
        if (comentario != null) {
            datos.put("comentario", comentario);
        }
        Destinatarios.Pedido pedido = Destinatarios.pedido()
                .persona(r.getSolicitanteId(), "SOLICITANTE")
                .persona(r.getReemplazanteId(), "REEMPLAZANTE");
        if (avisarCoordinadores) {
            pedido.coordinadoresDe(r.getSucursalId(), "COORDINADOR");
            if (!Objects.equals(r.getSucursalId(), r.getSucursalReemplazanteId())) {
                pedido.coordinadoresDe(r.getSucursalReemplazanteId(), "COORDINADOR_REEMPLAZANTE");
            }
        }
        datos.put("destinatarios", destinatarios.resolver(pedido));
        return datos;
    }

    private static Map<String, Object> datosBase(Reemplazo r, AsignacionTurno a) {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("reemplazoId", r.getId());
        datos.put("estado", r.getEstado());
        datos.put("tipo", r.getTipo());
        datos.put("asignacionId", r.getAsignacionTurnoId());
        datos.put("fecha", a == null ? null : a.getFecha().toString());
        datos.put("sucursalId", r.getSucursalId());
        datos.put("sucursalReemplazanteId", r.getSucursalReemplazanteId());
        datos.put("solicitanteId", r.getSolicitanteId());
        datos.put("reemplazanteId", r.getReemplazanteId());
        return datos;
    }
}
