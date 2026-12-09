package cl.turnojusto.turnos.configuracion;

import cl.turnojusto.turnos.calendario.AsignacionTurnoRepository;
import cl.turnojusto.turnos.comun.ConflictoException;
import cl.turnojusto.turnos.comun.RecursoNoEncontradoException;
import cl.turnojusto.turnos.comun.ReglaNegocioException;
import cl.turnojusto.turnos.configuracion.ConfigTurnoDtos.ConfigTurnoRequest;
import cl.turnojusto.turnos.configuracion.ConfigTurnoDtos.ConfigTurnoResponse;
import cl.turnojusto.turnos.integracion.ConsultaOrganizacion;
import cl.turnojusto.turnos.integracion.ConsultaOrganizacion.Equipo;
import cl.turnojusto.turnos.integracion.ConsultaOrganizacion.Sucursal;
import cl.turnojusto.turnos.seguridad.ContextoUsuario;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Casos de uso de la configuración de turnos (F5). El Administrador configura cualquier equipo
 * de su empresa y el Coordinador los de su sucursal. Reglas del plan de pruebas:
 * <ul>
 *   <li>CP-25: el turno se guarda aunque quede fuera del horario de la sucursal, con un aviso.</li>
 *   <li>CP-26: dotación entre 1 y 20 personas (validación del formulario, 400).</li>
 *   <li>CP-27: no se repite un turno activo del mismo equipo el mismo día y hora de inicio con
 *       vigencias que se cruzan (409).</li>
 *   <li>Un turno que ya se usa en un calendario publicado no se edita: se termina su vigencia y
 *       se crea uno nuevo, así los calendarios anteriores conservan su horario.</li>
 * </ul>
 */
@Service
public class ConfigTurnoService {

    private final ConfigTurnoRepository configuraciones;
    private final AsignacionTurnoRepository asignaciones;
    private final ConsultaOrganizacion organizacion;
    private final CatalogoTurnos catalogo;

    public ConfigTurnoService(ConfigTurnoRepository configuraciones, AsignacionTurnoRepository asignaciones,
                              ConsultaOrganizacion organizacion, CatalogoTurnos catalogo) {
        this.configuraciones = configuraciones;
        this.asignaciones = asignaciones;
        this.organizacion = organizacion;
        this.catalogo = catalogo;
    }

    /** Turnos de un equipo, o de todos los equipos visibles si no se indica equipo. */
    @Transactional(readOnly = true)
    public List<ConfigTurnoResponse> listar(ContextoUsuario ctx, Long equipoId) {
        List<ConfigTurno> lista;
        if (equipoId != null) {
            lista = configuraciones.findByEmpresaIdAndEquipoIdOrderByDiaSemanaAscHoraInicioAsc(ctx.empresaId(), equipoId);
        } else if (ctx.esAdministrador()) {
            lista = configuraciones.findByEmpresaIdOrderByEquipoIdAscDiaSemanaAscHoraInicioAsc(ctx.empresaId());
        } else {
            lista = configuraciones.findByEmpresaIdAndSucursalIdOrderByEquipoIdAscDiaSemanaAscHoraInicioAsc(
                    ctx.empresaId(), ctx.sucursalId());
        }
        return lista.stream().filter(c -> visible(ctx, c)).map(ConfigTurnoResponse::de).toList();
    }

    @Transactional
    public ConfigTurnoResponse crear(ContextoUsuario ctx, ConfigTurnoRequest req) {
        Equipo equipo = equipoGestionable(ctx, req.equipoId());
        Sucursal sucursal = organizacion.sucursal(equipo.sucursalId());
        validarDuplicado(req, null);
        ConfigTurno c = new ConfigTurno(ctx.empresaId(), equipo.sucursalId(), equipo.id());
        definir(c, req, sucursal);
        c.auditar(ctx.oid());
        ConfigTurno guardado = configuraciones.save(c);
        catalogo.invalidar();
        return ConfigTurnoResponse.de(guardado);
    }

    @Transactional
    public ConfigTurnoResponse actualizar(ContextoUsuario ctx, Long id, ConfigTurnoRequest req) {
        ConfigTurno c = cargar(ctx, id);
        if (!Objects.equals(c.getEquipoId(), req.equipoId())) {
            throw new ReglaNegocioException("Un turno no se puede mover a otro equipo; crea uno nuevo");
        }
        if (asignaciones.existsByConfigTurnoId(id)) {
            throw new ReglaNegocioException("Este turno ya se usa en un calendario publicado: termina su vigencia y "
                    + "crea uno nuevo con el cambio");
        }
        validarDuplicado(req, id);
        definir(c, req, organizacion.sucursal(c.getSucursalId()));
        c.auditar(ctx.oid());
        ConfigTurno guardado = configuraciones.save(c);
        catalogo.invalidar();
        return ConfigTurnoResponse.de(guardado);
    }

    @Transactional
    public ConfigTurnoResponse finalizarVigencia(ContextoUsuario ctx, Long id, java.time.LocalDate hasta) {
        ConfigTurno c = cargar(ctx, id);
        c.finalizarVigencia(hasta);
        c.auditar(ctx.oid());
        ConfigTurno guardado = configuraciones.save(c);
        catalogo.invalidar();
        return ConfigTurnoResponse.de(guardado);
    }

    @Transactional
    public ConfigTurnoResponse cambiarEstado(ContextoUsuario ctx, Long id, boolean activo) {
        ConfigTurno c = cargar(ctx, id);
        if (activo) {
            ConfigTurnoRequest comoReq = new ConfigTurnoRequest(c.getEquipoId(), c.getNombre(), c.getDiaSemana(),
                    c.getHoraInicio(), c.getHoraFin(), c.getPersonasRequeridas(), c.getVigenteDesde(), c.getVigenteHasta());
            validarDuplicado(comoReq, id);
        }
        c.cambiarEstado(activo);
        c.auditar(ctx.oid());
        ConfigTurno guardado = configuraciones.save(c);
        catalogo.invalidar();
        return ConfigTurnoResponse.de(guardado);
    }

    private void definir(ConfigTurno c, ConfigTurnoRequest req, Sucursal sucursal) {
        c.definir(req.nombre(), req.diaSemana(), req.horaInicio(), req.horaFin(), req.personasRequeridas(),
                req.vigenteDesde(), req.vigenteHasta(), sucursal.horaApertura(), sucursal.horaCierre());
    }

    private void validarDuplicado(ConfigTurnoRequest req, Long id) {
        boolean repetido = configuraciones
                .findByEquipoIdAndDiaSemanaAndHoraInicioAndActivoTrue(req.equipoId(), req.diaSemana(), req.horaInicio())
                .stream().filter(c -> !Objects.equals(c.getId(), id))
                .anyMatch(c -> c.seCruzaCon(req.vigenteDesde(), req.vigenteHasta()));
        if (repetido) {
            throw new ConflictoException("Ya existe un turno ese día y hora");
        }
    }

    private Equipo equipoGestionable(ContextoUsuario ctx, Long equipoId) {
        Equipo e = organizacion.equipo(equipoId);
        if (!ctx.esAdministrador() && !Objects.equals(e.sucursalId(), ctx.sucursalId())) {
            throw new RecursoNoEncontradoException("El equipo no existe");
        }
        if (!"ACTIVO".equals(e.estado())) {
            throw new ReglaNegocioException("El equipo está inactivo");
        }
        return e;
    }

    private ConfigTurno cargar(ContextoUsuario ctx, Long id) {
        ConfigTurno c = configuraciones.findByIdAndEmpresaId(id, ctx.empresaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("El turno no existe"));
        if (!visible(ctx, c)) {
            throw new RecursoNoEncontradoException("El turno no existe");
        }
        return c;
    }

    private static boolean visible(ContextoUsuario ctx, ConfigTurno c) {
        return ctx.esAdministrador() || Objects.equals(c.getSucursalId(), ctx.sucursalId());
    }
}
