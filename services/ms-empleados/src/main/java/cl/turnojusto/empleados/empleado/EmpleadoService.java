package cl.turnojusto.empleados.empleado;

import cl.turnojusto.empleados.comun.ConflictoException;
import cl.turnojusto.empleados.comun.Pagina;
import cl.turnojusto.empleados.comun.RecursoNoEncontradoException;
import cl.turnojusto.empleados.comun.ReglaNegocioException;
import cl.turnojusto.empleados.comun.Rut;
import cl.turnojusto.empleados.empleado.dto.ContactoResponse;
import cl.turnojusto.empleados.empleado.dto.ContactosRequest;
import cl.turnojusto.empleados.empleado.dto.DesactivacionRequest;
import cl.turnojusto.empleados.empleado.dto.EmpleadoRequest;
import cl.turnojusto.empleados.empleado.dto.DirectorioResponse;
import cl.turnojusto.empleados.empleado.dto.EmpleadoResponse;
import cl.turnojusto.empleados.empleado.dto.ResumenResponse;
import cl.turnojusto.empleados.empleado.dto.TrasladoRequest;
import cl.turnojusto.empleados.empleado.dto.TrasladoResponse;
import cl.turnojusto.empleados.integracion.InvitacionCuentas;
import cl.turnojusto.empleados.integracion.ValidadorUbicacion;
import cl.turnojusto.empleados.integracion.ValidadorUbicacion.Ubicacion;
import cl.turnojusto.empleados.outbox.RegistroEventos;
import cl.turnojusto.empleados.seguridad.ContextoUsuario;
import cl.turnojusto.empleados.seguridad.Rol;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Casos de uso de la gestión de empleados (funcionalidad F3).
 *
 * <p>Reglas de aislamiento: todo se filtra por la empresa del usuario; el Coordinador solo ve
 * su sucursal y el Empleado solo su propia ficha. Las escrituras son del Administrador.</p>
 */
@Service
public class EmpleadoService {

    private final EmpleadoRepository empleados;
    private final TrasladoRepository traslados;
    private final ValidadorUbicacion ubicacion;
    private final RegistroEventos eventos;
    private final InvitacionCuentas invitaciones;

    public EmpleadoService(EmpleadoRepository empleados, TrasladoRepository traslados, ValidadorUbicacion ubicacion,
                           RegistroEventos eventos, InvitacionCuentas invitaciones) {
        this.empleados = empleados;
        this.traslados = traslados;
        this.ubicacion = ubicacion;
        this.eventos = eventos;
        this.invitaciones = invitaciones;
    }

    @Transactional(readOnly = true)
    public Pagina<EmpleadoResponse> buscar(ContextoUsuario ctx, String texto, Long sucursalId, Long equipoId,
                                           EstadoEmpleado estado, int pagina, int tamano) {
        Long sucursalFiltro = sucursalId;
        if (ctx.rol() == Rol.COORDINADOR) {
            // El Coordinador solo puede ver su propia sucursal (caso CP-03).
            sucursalFiltro = ctx.sucursalId();
        } else if (ctx.rol() == Rol.EMPLEADO) {
            throw new AccessDeniedException("El rol Empleado no puede listar empleados");
        }
        List<Specification<Empleado>> filtros = Stream.of(EmpleadoSpecs.deEmpresa(ctx.empresaId()),
                        EmpleadoSpecs.deSucursal(sucursalFiltro), EmpleadoSpecs.deEquipo(equipoId),
                        EmpleadoSpecs.conEstado(estado), EmpleadoSpecs.texto(texto))
                .filter(Objects::nonNull).toList();
        var orden = Sort.by("apellidos", "nombres");
        var page = empleados.findAll(Specification.allOf(filtros),
                PageRequest.of(Math.max(pagina, 0), Math.clamp(tamano, 1, 100), orden));
        return Pagina.de(page, EmpleadoResponse::de);
    }

    /**
     * Directorio de la empresa: personas activas con nombre, sucursal y equipo. Lo usan todos los
     * roles para elegir quién cubre un turno (F10) y mostrar nombres en reportes; por eso no
     * incluye RUT ni correo.
     */
    @Transactional(readOnly = true)
    public List<DirectorioResponse> directorio(ContextoUsuario ctx, Long sucursalId) {
        return empleados.findByEmpresaIdAndEstadoOrderByApellidosAscNombresAsc(ctx.empresaId(), EstadoEmpleado.ACTIVO)
                .stream().filter(e -> sucursalId == null || sucursalId.equals(e.getSucursalId()))
                .map(DirectorioResponse::de).toList();
    }

    /**
     * Contactos para los avisos por correo (F11): las personas activas indicadas y los
     * coordinadores activos de las sucursales indicadas, siempre de la empresa del usuario.
     */
    @Transactional(readOnly = true)
    public List<ContactoResponse> contactos(ContextoUsuario ctx, ContactosRequest req) {
        Set<Long> ids = req.ids() == null ? Set.of() : new HashSet<>(req.ids());
        Set<Long> sucursales = req.coordinadoresDeSucursales() == null ? Set.of()
                : new HashSet<>(req.coordinadoresDeSucursales());
        return empleados.findByEmpresaIdAndEstadoOrderByApellidosAscNombresAsc(ctx.empresaId(), EstadoEmpleado.ACTIVO)
                .stream()
                .filter(e -> ids.contains(e.getId())
                        || (e.getRol() == Rol.COORDINADOR && sucursales.contains(e.getSucursalId())))
                .map(ContactoResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public EmpleadoResponse obtener(ContextoUsuario ctx, Long id) {
        return EmpleadoResponse.de(cargarVisible(ctx, id));
    }

    @Transactional
    public EmpleadoResponse crear(ContextoUsuario ctx, EmpleadoRequest req) {
        exigirGestionPropia(ctx, req.sucursalId(), Rol.EMPLEADO, req.rol());
        String rut = Rut.normalizar(req.rut());
        String correo = req.correo().trim().toLowerCase();
        if (empleados.existsByEmpresaIdAndRut(ctx.empresaId(), rut)) {
            throw new ConflictoException("Ya existe un empleado con el RUT " + rut + " en la empresa");
        }
        if (empleados.existsByEmpresaIdAndCorreoIgnoreCase(ctx.empresaId(), correo)) {
            throw new ConflictoException("Ya existe un empleado con el correo " + correo + " en la empresa");
        }
        ubicacion.validar(req.sucursalId(), req.equipoId());
        Empleado e = new Empleado(ctx.empresaId(), req.sucursalId(), req.equipoId(), rut, req.nombres().trim(),
                req.apellidos().trim(), correo, req.fechaIngresoRotacion(), req.rol());
        e.actualizarDatos(rut, req.nombres().trim(), req.apellidos().trim(), correo, vacioANull(req.telefono()),
                vacioANull(req.cargo()), req.rol(), req.fechaIngresoRotacion());
        e.auditar(ctx.oid());
        Empleado guardado = empleados.save(e);
        Map<String, Object> datosRegistro = datosEvento(guardado);
        datosRegistro.put("nombre", guardado.getNombres() + " " + guardado.getApellidos());
        Map<String, Object> nuevo = new HashMap<>();
        nuevo.put("empleadoId", guardado.getId());
        nuevo.put("nombre", guardado.getNombres());
        nuevo.put("correo", guardado.getCorreo());
        nuevo.put("motivo", "NUEVO");
        datosRegistro.put("destinatarios", List.of(nuevo));
        eventos.registrar(ctx.empresaId(), "EmpleadoRegistrado", guardado.getId(), datosRegistro);
        // La ficha queda en Oracle; la cuenta para iniciar sesión se crea en Entra (IDaaS) después
        // del commit y fuera de esta solicitud (D-19: antes el registro esperaba ~15 s a Graph).
        invitaciones.invitarDespuesDelCommit(guardado.getId(), correo, e.getNombres() + " " + e.getApellidos());
        return EmpleadoResponse.de(guardado);
    }

    @Transactional
    public EmpleadoResponse actualizar(ContextoUsuario ctx, Long id, EmpleadoRequest req) {
        Empleado e = cargarVisible(ctx, id);
        exigirGestionPropia(ctx, e.getSucursalId(), e.getRol(), req.rol());
        String rut = Rut.normalizar(req.rut());
        String correo = req.correo().trim().toLowerCase();
        if (empleados.existsByEmpresaIdAndRutAndIdNot(ctx.empresaId(), rut, id)) {
            throw new ConflictoException("Ya existe otro empleado con el RUT " + rut + " en la empresa");
        }
        if (empleados.existsByEmpresaIdAndCorreoIgnoreCaseAndIdNot(ctx.empresaId(), correo, id)) {
            throw new ConflictoException("Ya existe otro empleado con el correo " + correo + " en la empresa");
        }
        if (!Objects.equals(e.getSucursalId(), req.sucursalId()) || !Objects.equals(e.getEquipoId(), req.equipoId())) {
            throw new ReglaNegocioException("Para cambiar la sucursal o el equipo usa la opción Trasladar");
        }
        if (Objects.equals(e.getId(), ctx.empleadoId()) && req.rol() != ctx.rol()) {
            throw new ReglaNegocioException("No puedes cambiar tu propio rol");
        }
        e.actualizarDatos(rut, req.nombres().trim(), req.apellidos().trim(), correo, vacioANull(req.telefono()),
                vacioANull(req.cargo()), req.rol(), req.fechaIngresoRotacion());
        e.auditar(ctx.oid());
        return EmpleadoResponse.de(empleados.save(e));
    }

    @Transactional
    public EmpleadoResponse trasladar(ContextoUsuario ctx, Long id, TrasladoRequest req) {
        Empleado e = cargar(ctx, id);
        Ubicacion destino = ubicacion.validar(req.sucursalDestinoId(), req.equipoDestinoId());
        Traslado t = new Traslado(e, req.sucursalDestinoId(), req.equipoDestinoId(), req.fechaEfectiva(),
                vacioANull(req.motivo()));
        t.auditar(ctx.oid());
        e.trasladar(req.sucursalDestinoId(), req.equipoDestinoId());
        e.auditar(ctx.oid());
        traslados.save(t);
        Empleado guardado = empleados.save(e);
        Map<String, Object> datos = datosEvento(guardado);
        datos.put("sucursalOrigenId", t.getSucursalOrigenId());
        datos.put("equipoOrigenId", t.getEquipoOrigenId());
        datos.put("fechaEfectiva", req.fechaEfectiva().toString());
        datos.put("nombre", guardado.getNombres() + " " + guardado.getApellidos());
        if (destino != null) {
            datos.put("sucursalDestino", destino.sucursal());
            datos.put("equipoDestino", destino.equipo());
        }
        datos.put("destinatarios", destinatariosTraslado(ctx, guardado, t.getSucursalOrigenId()));
        eventos.registrar(ctx.empresaId(), "EmpleadoTrasladado", guardado.getId(), datos);
        return EmpleadoResponse.de(guardado);
    }

    @Transactional
    public EmpleadoResponse desactivar(ContextoUsuario ctx, Long id, DesactivacionRequest req) {
        Empleado e = cargar(ctx, id);
        if (Objects.equals(e.getId(), ctx.empleadoId())) {
            throw new ReglaNegocioException("No puedes desactivar tu propia cuenta");
        }
        e.desactivar(req.fecha(), req.motivo().trim());
        e.auditar(ctx.oid());
        Empleado guardado = empleados.save(e);
        Map<String, Object> datos = datosEvento(guardado);
        datos.put("fechaDesactivacion", req.fecha().toString());
        datos.put("nombre", guardado.getNombres() + " " + guardado.getApellidos());
        datos.put("destinatarios", coordinadoresDe(ctx, guardado));
        eventos.registrar(ctx.empresaId(), "EmpleadoDesactivado", guardado.getId(), datos);
        return EmpleadoResponse.de(guardado);
    }

    @Transactional
    public EmpleadoResponse reactivar(ContextoUsuario ctx, Long id) {
        Empleado e = cargar(ctx, id);
        ubicacion.validar(e.getSucursalId(), e.getEquipoId());
        e.reactivar();
        e.auditar(ctx.oid());
        Empleado guardado = empleados.save(e);
        eventos.registrar(ctx.empresaId(), "EmpleadoReactivado", guardado.getId(), datosEvento(guardado));
        return EmpleadoResponse.de(guardado);
    }

    @Transactional(readOnly = true)
    public List<TrasladoResponse> historialTraslados(ContextoUsuario ctx, Long id) {
        cargarVisible(ctx, id);
        return traslados.findByEmpleadoIdOrderByFechaEfectivaDesc(id).stream().map(TrasladoResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public ResumenResponse resumen(ContextoUsuario ctx) {
        // D-22: el Coordinador ve solo las fichas de su sucursal; el Administrador, las de la empresa.
        if (ctx.rol() == Rol.COORDINADOR) {
            return new ResumenResponse(
                    empleados.countByEmpresaIdAndSucursalIdAndEstado(ctx.empresaId(), ctx.sucursalId(), EstadoEmpleado.ACTIVO),
                    empleados.countByEmpresaIdAndSucursalIdAndEstado(ctx.empresaId(), ctx.sucursalId(), EstadoEmpleado.INACTIVO));
        }
        return new ResumenResponse(empleados.countByEmpresaIdAndEstado(ctx.empresaId(), EstadoEmpleado.ACTIVO),
                empleados.countByEmpresaIdAndEstado(ctx.empresaId(), EstadoEmpleado.INACTIVO));
    }

    /**
     * El Coordinador registra y edita las fichas de su propia sucursal (CP-20 a CP-24), solo de
     * personas con rol Empleado y sin poder asignar otro rol: así no puede crear coordinadores ni
     * administradores ni tocar a otra sucursal (CP-03, CP-34). Los traslados, desactivaciones y
     * cambios de rol quedan en manos del Administrador.
     */
    private static void exigirGestionPropia(ContextoUsuario ctx, Long sucursalId, Rol rolActual, Rol rolNuevo) {
        if (ctx.rol() != Rol.COORDINADOR) {
            return;
        }
        if (!Objects.equals(sucursalId, ctx.sucursalId())) {
            throw new AccessDeniedException("Solo puedes registrar o editar personas de tu sucursal");
        }
        if (rolActual != Rol.EMPLEADO || rolNuevo != Rol.EMPLEADO) {
            throw new AccessDeniedException("Un coordinador solo registra o edita personas con rol Empleado");
        }
    }

    /** Carga una ficha de la empresa del usuario; si es de otra empresa responde 404. */
    private Empleado cargar(ContextoUsuario ctx, Long id) {
        return empleados.findByIdAndEmpresaId(id, ctx.empresaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("El empleado no existe"));
    }

    /** Además aplica la regla de visibilidad por rol. */
    private Empleado cargarVisible(ContextoUsuario ctx, Long id) {
        Empleado e = cargar(ctx, id);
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

    /**
     * A quién avisar de un traslado: a la persona y a los coordinadores de la sucursal de destino
     * y de la de origen (si cambió de sucursal).
     */
    private List<Map<String, Object>> destinatariosTraslado(ContextoUsuario ctx, Empleado trasladado,
                                                             Long sucursalOrigenId) {
        List<Map<String, Object>> lista = new ArrayList<>();
        lista.add(destinatario(trasladado, "TRASLADADO"));
        for (Empleado c : empleados.findByEmpresaIdAndEstadoOrderByApellidosAscNombresAsc(ctx.empresaId(),
                EstadoEmpleado.ACTIVO)) {
            if (c.getRol() != Rol.COORDINADOR || Objects.equals(c.getId(), trasladado.getId())) {
                continue;
            }
            if (Objects.equals(c.getSucursalId(), trasladado.getSucursalId())) {
                lista.add(destinatario(c, "COORDINADOR_DESTINO"));
            } else if (Objects.equals(c.getSucursalId(), sucursalOrigenId)) {
                lista.add(destinatario(c, "COORDINADOR_ORIGEN"));
            }
        }
        return lista;
    }

    /** Coordinadores de la sucursal de la persona desactivada (deben reasignar sus turnos futuros). */
    private List<Map<String, Object>> coordinadoresDe(ContextoUsuario ctx, Empleado persona) {
        return empleados.findByEmpresaIdAndEstadoOrderByApellidosAscNombresAsc(ctx.empresaId(), EstadoEmpleado.ACTIVO)
                .stream()
                .filter(c -> c.getRol() == Rol.COORDINADOR && !Objects.equals(c.getId(), persona.getId())
                        && Objects.equals(c.getSucursalId(), persona.getSucursalId()))
                .map(c -> destinatario(c, "COORDINADOR_ORIGEN")).toList();
    }

    private static Map<String, Object> destinatario(Empleado e, String motivo) {
        Map<String, Object> d = new HashMap<>();
        d.put("empleadoId", e.getId());
        d.put("nombre", e.getNombres() + " " + e.getApellidos());
        d.put("correo", e.getCorreo());
        d.put("motivo", motivo);
        return d;
    }

    private static Map<String, Object> datosEvento(Empleado e) {
        Map<String, Object> datos = new HashMap<>();
        datos.put("empleadoId", e.getId());
        datos.put("empresaId", e.getEmpresaId());
        datos.put("sucursalId", e.getSucursalId());
        datos.put("equipoId", e.getEquipoId());
        datos.put("estado", e.getEstado().name());
        return datos;
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
