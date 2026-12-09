package cl.turnojusto.asignacion.propuesta;

import cl.turnojusto.asignacion.algoritmo.AsignadorEquitativo;
import cl.turnojusto.asignacion.algoritmo.ExpansorCalendario;
import cl.turnojusto.asignacion.algoritmo.ExpansorCalendario.Expansion;
import cl.turnojusto.asignacion.algoritmo.Persona;
import cl.turnojusto.asignacion.algoritmo.Persona.Rango;
import cl.turnojusto.asignacion.algoritmo.ResultadoAsignacion;
import cl.turnojusto.asignacion.algoritmo.ResultadoAsignacion.Cuota;
import cl.turnojusto.asignacion.algoritmo.TurnoTipo;
import cl.turnojusto.asignacion.comun.RecursoNoEncontradoException;
import cl.turnojusto.asignacion.comun.ReglaNegocioException;
import cl.turnojusto.asignacion.integracion.FuentesAsignacion;
import cl.turnojusto.asignacion.integracion.FuentesAsignacion.AsignacionPublicada;
import cl.turnojusto.asignacion.integracion.FuentesAsignacion.CalendarioPublicado;
import cl.turnojusto.asignacion.integracion.FuentesAsignacion.Equipo;
import cl.turnojusto.asignacion.integracion.FuentesAsignacion.Integrante;
import cl.turnojusto.asignacion.integracion.FuentesAsignacion.SolicitudPublicacion;
import cl.turnojusto.asignacion.propuesta.PropuestaDtos.PropuestaResponse;
import cl.turnojusto.asignacion.seguridad.ContextoUsuario;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Casos de uso de la generación automática equitativa (F8): generar la propuesta de un mes,
 * ajustarla a mano antes de publicar (CP-07) y publicarla como calendario en ms-turnos.
 * El Administrador opera sobre cualquier equipo de su empresa y el Coordinador sobre los de su
 * sucursal; ms-organizacion responde 404 si el equipo no es visible para el usuario.
 */
@Service
public class PropuestaService {

    private static final Logger LOG = LoggerFactory.getLogger(PropuestaService.class);
    private static final List<String> VIGENTES = List.of(Propuesta.GENERADA, Propuesta.AJUSTADA);

    private final PropuestaRepository propuestas;
    private final FuentesAsignacion fuentes;
    private final AsignadorEquitativo asignador;
    private final Clock reloj;
    private final CacheVigentes cache;

    public PropuestaService(PropuestaRepository propuestas, FuentesAsignacion fuentes, Optional<Clock> reloj) {
        this.propuestas = propuestas;
        this.fuentes = fuentes;
        this.asignador = new AsignadorEquitativo();
        this.reloj = reloj.orElse(Clock.systemDefaultZone());
        this.cache = new CacheVigentes(this.reloj);
    }

    @Transactional
    public PropuestaResponse generar(ContextoUsuario ctx, Long equipoId, int anio, int mes) {
        long inicio = System.nanoTime();
        cache.invalidar();
        YearMonth periodo = YearMonth.of(anio, mes);
        if (periodo.isBefore(YearMonth.now(reloj))) {
            throw new ReglaNegocioException("No se generan propuestas de meses que ya pasaron");
        }
        Equipo equipo = equipoVisible(ctx, equipoId);
        if (!"ACTIVO".equals(equipo.estado())) {
            throw new ReglaNegocioException("El equipo está inactivo");
        }
        LocalDate desde = periodo.atDay(1);
        LocalDate hasta = periodo.atEndOfMonth();

        List<TurnoTipo> tipos = fuentes.turnos(equipoId).stream()
                .map(t -> new TurnoTipo(t.id(), t.nombre(), t.diaSemana(), t.horaInicio(), t.horaFin(),
                        t.personasRequeridas(), t.vigenteDesde(), t.vigenteHasta(), t.activo()))
                .toList();
        Map<LocalDate, String> feriados = fuentes.feriados(equipo.sucursalId(), desde, hasta).stream()
                .collect(Collectors.toMap(FuentesAsignacion.Feriado::fecha, FuentesAsignacion.Feriado::nombre,
                        (a, b) -> a));
        Expansion expansion = ExpansorCalendario.expandir(periodo, tipos, feriados);
        if (expansion.turnos().isEmpty()) {
            throw new ReglaNegocioException(tipos.isEmpty()
                    ? "El equipo no tiene turnos configurados; créalos en Configuración de turnos"
                    : "No hay turnos que asignar en " + nombreMes(periodo) + " (revisa la vigencia y los feriados)");
        }
        List<Integrante> integrantes = fuentes.integrantes(equipoId).stream()
                .filter(i -> Objects.equals(i.equipoId(), equipoId)).toList();
        if (integrantes.isEmpty()) {
            throw new ReglaNegocioException("El equipo no tiene integrantes");
        }
        Map<Long, List<Rango>> restricciones = fuentes.restricciones(equipoId, desde, hasta).stream()
                .collect(Collectors.groupingBy(FuentesAsignacion.Restriccion::empleadoId,
                        Collectors.mapping(r -> new Rango(r.fechaDesde(), r.fechaHasta()), Collectors.toList())));
        Map<Long, Double> deficitPrevio = deficitPrevio(ctx, equipoId, periodo);

        List<Persona> personas = integrantes.stream().map(i -> new Persona(i.id(), i.fechaIngresoRotacion(),
                "INACTIVO".equals(i.estado()) ? Optional.ofNullable(i.fechaDesactivacion()).orElse(desde) : null,
                restricciones.getOrDefault(i.id(), List.of()), deficitPrevio.getOrDefault(i.id(), 0.0))).toList();

        ResultadoAsignacion r = asignador.asignar(expansion.turnos(), personas);

        // Una sola propuesta vigente por equipo y mes: la anterior sin publicar se descarta
        propuestas.findByEmpresaIdAndEquipoIdAndAnioAndMesAndEstadoIn(ctx.empresaId(), equipoId, anio, mes, VIGENTES)
                .forEach(Propuesta::descartar);
        propuestas.flush();

        Propuesta p = new Propuesta(ctx.empresaId(), equipo.sucursalId(), equipoId, anio, mes, ctx.oid());
        r.cuotas().forEach(c -> p.agregar(new PropuestaCuota(ctx.empresaId(), c.empleadoId(), c.capacidad(),
                c.cuotaEsperada(), c.asignados(), c.deficitPrevio(), c.desviacion())));
        r.asignaciones().forEach(a -> p.agregar(new PropuestaDetalle(ctx.empresaId(), a.configTurnoId(), a.fecha(),
                a.empleadoId(), a.excepcion(), a.motivoExcepcion())));
        r.excepciones().forEach(e -> p.agregar(new PropuestaExcepcion(ctx.empresaId(), e.configTurnoId(), e.fecha(),
                e.tipo().name(), e.empleadoId(), e.cupos(), e.motivo())));
        long duracion = (System.nanoTime() - inicio) / 1_000_000;
        p.registrarIndicadores(r.totalTurnosPersona(), r.sumaCapacidad(), r.desviacionMaxima(), r.pctExcepciones(),
                duracion, expansion.omitidos().size());
        Propuesta guardada = propuestas.save(p);
        propuestas.flush();
        // O-8 (S8): el tiempo total incluye guardar las filas en Oracle, que era la parte más lenta (D-16)
        long total = (System.nanoTime() - inicio) / 1_000_000;
        LOG.info("Propuesta {} del equipo {} para {}: T={}, Σc={}, desviación máxima {}, {} ms de cálculo, "
                + "{} ms con el guardado ({} filas)", guardada.getId(), equipoId, periodo, r.totalTurnosPersona(),
                r.sumaCapacidad(), r.desviacionMaxima(), duracion, total,
                1 + r.cuotas().size() + r.asignaciones().size() + r.excepciones().size());
        return PropuestaResponse.de(guardada);
    }

    @Transactional(readOnly = true)
    public PropuestaResponse obtener(ContextoUsuario ctx, Long id) {
        return PropuestaResponse.de(cargar(ctx, id));
    }

    /** Propuesta más reciente del equipo y mes que no fue descartada, si existe. */
    @Transactional(readOnly = true)
    public Optional<PropuestaResponse> vigente(ContextoUsuario ctx, Long equipoId, int anio, int mes) {
        // O-9 (S8): la propuesta del mes se arma con cuatro consultas entre nubes; se guarda en caché (D-17)
        return cache.candidatas(ctx.empresaId(), equipoId, anio, mes, () -> propuestas
                        .findByEmpresaIdAndEquipoIdAndAnioAndMesAndEstadoIn(ctx.empresaId(), equipoId, anio, mes,
                                List.of(Propuesta.GENERADA, Propuesta.AJUSTADA, Propuesta.PUBLICADA))
                        .stream().map(PropuestaResponse::de).toList())
                .stream()
                .filter(p -> ctx.esAdministrador() || Objects.equals(p.sucursalId(), ctx.sucursalId()))
                .max(java.util.Comparator.comparing(PropuestaResponse::generadaEn));
    }

    /**
     * El coordinador cambia a la persona de un turno. Solo se acepta a un integrante del
     * equipo que esté disponible ese día y que no esté ya en el mismo turno; la cuota de cada
     * persona se recalcula y la propuesta queda AJUSTADA.
     */
    @Transactional
    public PropuestaResponse editar(ContextoUsuario ctx, Long id, Long detalleId, Long nuevoEmpleadoId) {
        Propuesta p = cargar(ctx, id);
        p.exigirEditable();
        cache.invalidar();
        PropuestaDetalle detalle = p.getDetalles().stream().filter(d -> d.getId().equals(detalleId)).findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("El turno no pertenece a la propuesta"));
        if (detalle.getEmpleadoId().equals(nuevoEmpleadoId)) {
            return PropuestaResponse.de(p);
        }
        if (p.getCuotas().stream().noneMatch(c -> c.getEmpleadoId().equals(nuevoEmpleadoId))) {
            throw new ReglaNegocioException("La persona no pertenece al equipo");
        }
        boolean yaEnElTurno = p.getDetalles().stream().anyMatch(d -> d.getFecha().equals(detalle.getFecha())
                && d.getConfigTurnoId().equals(detalle.getConfigTurnoId()) && d.getEmpleadoId().equals(nuevoEmpleadoId));
        if (yaEnElTurno) {
            throw new ReglaNegocioException("La persona ya está asignada a ese turno");
        }
        Integrante integrante = fuentes.integrantes(p.getEquipoId()).stream()
                .filter(i -> i.id().equals(nuevoEmpleadoId)).findFirst()
                .orElseThrow(() -> new ReglaNegocioException("La persona ya no pertenece al equipo"));
        Persona persona = new Persona(integrante.id(), integrante.fechaIngresoRotacion(),
                "INACTIVO".equals(integrante.estado()) ? integrante.fechaDesactivacion() : null,
                fuentes.restricciones(p.getEquipoId(), detalle.getFecha(), detalle.getFecha()).stream()
                        .filter(r -> r.empleadoId().equals(nuevoEmpleadoId))
                        .map(r -> new Rango(r.fechaDesde(), r.fechaHasta())).toList(), 0);
        if (!persona.disponibleEn(detalle.getFecha())) {
            throw new ReglaNegocioException("La persona no está disponible el " + detalle.getFecha()
                    + " (registró que no puede, aún no ingresa a la rotación o está desactivada)");
        }

        detalle.reemplazarPor(nuevoEmpleadoId);
        recalcularCuotas(p);
        return PropuestaResponse.de(propuestas.saveAndFlush(p));
    }

    /** Publica la propuesta como calendario del mes en ms-turnos (versión 1, 2, …). */
    @Transactional
    public PropuestaResponse publicar(ContextoUsuario ctx, Long id) {
        Propuesta p = cargar(ctx, id);
        p.exigirEditable();
        cache.invalidar();
        if (p.getDetalles().isEmpty()) {
            throw new ReglaNegocioException("La propuesta no tiene turnos asignados");
        }
        List<AsignacionPublicada> asignaciones = p.getDetalles().stream().map(d -> new AsignacionPublicada(
                d.getConfigTurnoId(), d.getFecha(), d.getEmpleadoId(), d.getEsExcepcion(), d.getMotivoExcepcion(),
                d.getEmpleadoOriginalId())).toList();
        CalendarioPublicado calendario = fuentes.publicar(new SolicitudPublicacion(p.getEquipoId(), p.getAnio(),
                p.getMes(), p.getId(), asignaciones));
        p.publicar(calendario.id(), ctx.oid());
        LOG.info("Propuesta {} publicada como calendario {} versión {}", p.getId(), calendario.id(),
                calendario.version());
        return PropuestaResponse.de(propuestas.saveAndFlush(p));
    }

    @Transactional
    public PropuestaResponse descartar(ContextoUsuario ctx, Long id) {
        Propuesta p = cargar(ctx, id);
        cache.invalidar();
        p.descartar();
        return PropuestaResponse.de(propuestas.saveAndFlush(p));
    }

    private void recalcularCuotas(Propuesta p) {
        Map<Long, Integer> conteo = new HashMap<>();
        p.getDetalles().forEach(d -> conteo.merge(d.getEmpleadoId(), 1, Integer::sum));
        List<Cuota> nuevas = AsignadorEquitativo.recalcular(p.getCuotas().stream().map(c -> new Cuota(
                c.getEmpleadoId(), c.getCapacidad(), c.getCuotaEsperada(), c.getTurnosAsignados(),
                c.getDeficitPrevio(), c.getDesviacion())).toList(), conteo);
        Map<Long, Cuota> porPersona = nuevas.stream().collect(Collectors.toMap(Cuota::empleadoId, Function.identity()));
        p.getCuotas().forEach(c -> {
            Cuota n = porPersona.get(c.getEmpleadoId());
            c.actualizar(n.asignados(), n.desviacion());
        });
        p.marcarAjustada(nuevas.stream().mapToDouble(c -> Math.abs(c.desviacion())).max().orElse(0));
    }

    /** Déficit de cada persona al cierre del último mes publicado: −d (positivo si se le deben turnos). */
    private Map<Long, Double> deficitPrevio(ContextoUsuario ctx, Long equipoId, YearMonth periodo) {
        return propuestas.publicadasAnteriores(ctx.empresaId(), equipoId, periodo.getYear() * 100 + periodo.getMonthValue())
                .stream().findFirst()
                .map(anterior -> anterior.getCuotas().stream()
                        .collect(Collectors.toMap(PropuestaCuota::getEmpleadoId, c -> -c.getDesviacion())))
                .orElse(Map.of());
    }

    private Equipo equipoVisible(ContextoUsuario ctx, Long equipoId) {
        Equipo e = fuentes.equipo(equipoId);
        if (!ctx.esAdministrador() && !Objects.equals(e.sucursalId(), ctx.sucursalId())) {
            throw new RecursoNoEncontradoException("El equipo no existe");
        }
        return e;
    }

    private Propuesta cargar(ContextoUsuario ctx, Long id) {
        Propuesta p = propuestas.findByIdAndEmpresaId(id, ctx.empresaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("La propuesta no existe"));
        if (!visible(ctx, p)) {
            throw new RecursoNoEncontradoException("La propuesta no existe");
        }
        return p;
    }

    private static boolean visible(ContextoUsuario ctx, Propuesta p) {
        return ctx.esAdministrador() || Objects.equals(p.getSucursalId(), ctx.sucursalId());
    }

    private static String nombreMes(YearMonth m) {
        return m.getMonth().getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.forLanguageTag("es-CL"))
                + " de " + m.getYear();
    }
}
