package cl.turnojusto.organizacion.feriado;

import cl.turnojusto.organizacion.comun.ConflictoException;
import cl.turnojusto.organizacion.comun.RecursoNoEncontradoException;
import cl.turnojusto.organizacion.comun.ReglaNegocioException;
import cl.turnojusto.organizacion.feriado.FeriadoDtos.DiaEspecialRequest;
import cl.turnojusto.organizacion.feriado.FeriadoDtos.FeriadoResponse;
import cl.turnojusto.organizacion.seguridad.ContextoUsuario;
import cl.turnojusto.organizacion.sucursal.Sucursal;
import cl.turnojusto.organizacion.sucursal.SucursalRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Calendario de feriados (F6). Una sucursal ve los feriados nacionales, los regionales de su
 * región y sus propios días especiales; ms-asignacion no genera turnos en esas fechas (CP-04 y
 * CP-32). Los feriados nacionales y regionales son comunes a todas las empresas y no se editan
 * desde la aplicación; los días especiales los registra el Administrador (cualquier sucursal) o
 * el Coordinador (la suya).
 */
@Service
public class FeriadoService {

    private final FeriadoRepository feriados;
    private final SucursalRepository sucursales;
    private final Clock reloj;

    public FeriadoService(FeriadoRepository feriados, SucursalRepository sucursales, Optional<Clock> reloj) {
        this.feriados = feriados;
        this.sucursales = sucursales;
        this.reloj = reloj.orElse(Clock.systemDefaultZone());
    }

    @Transactional(readOnly = true)
    public List<FeriadoResponse> listar(ContextoUsuario ctx, Long sucursalId, LocalDate desde, LocalDate hasta) {
        LocalDate inicio = desde != null ? desde : LocalDate.now(reloj).withDayOfYear(1);
        LocalDate fin = hasta != null ? hasta : inicio.plusYears(1).minusDays(1);
        if (fin.isBefore(inicio) || inicio.plusYears(2).isBefore(fin)) {
            throw new ReglaNegocioException("El rango de fechas no es válido (máximo dos años)");
        }
        Long filtro = ctx.esAdministrador() ? sucursalId : ctx.sucursalId();
        String region = null;
        if (filtro != null) {
            region = sucursalVisible(ctx, filtro).getRegionCodigo();
        }
        List<Feriado> lista = new ArrayList<>(feriados.comunes(inicio, fin, region));
        lista.addAll(feriados.especiales(ctx.empresaId(), filtro, inicio, fin));
        return lista.stream().sorted(Comparator.comparing(Feriado::getFecha))
                .map(f -> aRespuesta(ctx, f)).toList();
    }

    @Transactional
    public FeriadoResponse crearDiaEspecial(ContextoUsuario ctx, DiaEspecialRequest req) {
        Sucursal s = sucursalVisible(ctx, req.sucursalId());
        if (!ctx.esAdministrador() && !Objects.equals(s.getId(), ctx.sucursalId())) {
            throw new RecursoNoEncontradoException("La sucursal no existe");
        }
        if (req.fecha().isBefore(LocalDate.now(reloj))) {
            throw new ReglaNegocioException("No se registran días especiales en fechas pasadas");
        }
        feriados.comunes(req.fecha(), req.fecha(), s.getRegionCodigo()).stream().findFirst().ifPresent(f -> {
            throw new ReglaNegocioException("Ese día ya es feriado: " + f.getNombre());
        });
        if (feriados.existsByAlcanceAndSucursalIdAndFecha(Feriado.SUCURSAL, s.getId(), req.fecha())) {
            throw new ConflictoException("La sucursal ya tiene un día especial en esa fecha");
        }
        Feriado f = Feriado.diaEspecial(ctx.empresaId(), s.getId(), req.fecha(), req.nombre());
        f.auditar(ctx.oid());
        return aRespuesta(ctx, feriados.save(f));
    }

    @Transactional
    public void eliminar(ContextoUsuario ctx, Long id) {
        Feriado f = feriados.findByIdAndEmpresaId(id, ctx.empresaId())
                .filter(Feriado::esDiaEspecial)
                .filter(x -> ctx.esAdministrador() || Objects.equals(x.getSucursalId(), ctx.sucursalId()))
                .orElseThrow(() -> new RecursoNoEncontradoException("El día especial no existe"));
        feriados.delete(f);
    }

    private Sucursal sucursalVisible(ContextoUsuario ctx, Long sucursalId) {
        Sucursal s = sucursales.findByIdAndEmpresaId(sucursalId, ctx.empresaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("La sucursal no existe"));
        if (!ctx.esAdministrador() && !Objects.equals(s.getId(), ctx.sucursalId())) {
            throw new RecursoNoEncontradoException("La sucursal no existe");
        }
        return s;
    }

    private static FeriadoResponse aRespuesta(ContextoUsuario ctx, Feriado f) {
        boolean editable = f.esDiaEspecial() && !ctx.rol().name().equals("EMPLEADO")
                && (ctx.esAdministrador() || Objects.equals(f.getSucursalId(), ctx.sucursalId()));
        return new FeriadoResponse(f.getId(), f.getFecha(), f.getNombre(), f.getAlcance(), f.getRegionCodigo(),
                f.getSucursalId(), f.getIrrenunciable(), editable);
    }
}
