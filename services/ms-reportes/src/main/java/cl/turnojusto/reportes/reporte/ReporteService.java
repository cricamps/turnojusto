package cl.turnojusto.reportes.reporte;

import cl.turnojusto.reportes.comun.RecursoNoEncontradoException;
import cl.turnojusto.reportes.comun.ReglaNegocioException;
import cl.turnojusto.reportes.integracion.FuentesReportes;
import cl.turnojusto.reportes.integracion.FuentesReportes.Cuota;
import cl.turnojusto.reportes.integracion.FuentesReportes.ReemplazoAprobado;
import cl.turnojusto.reportes.integracion.FuentesReportes.TurnoPublicado;
import cl.turnojusto.reportes.reporte.CalculadoraEquidad.Entrada;
import cl.turnojusto.reportes.reporte.CalculadoraEquidad.Resultado;
import cl.turnojusto.reportes.reporte.ReporteDtos.ReporteEquidad;
import cl.turnojusto.reportes.seguridad.ContextoUsuario;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;

/**
 * Arma el reporte de equidad (F11) leyendo en línea los datos de los otros microservicios con el
 * token del usuario. El Administrador ve la empresa y puede filtrar por sucursal; el Coordinador
 * ve solo su sucursal (ms-turnos ya filtra por rol, y aquí se refuerza).
 */
@Service
public class ReporteService {

    static final ZoneId ZONA = ZoneId.of("America/Santiago");
    private static final int MAXIMO_MESES = 24;

    private final FuentesReportes fuentes;

    public ReporteService(FuentesReportes fuentes) {
        this.fuentes = fuentes;
    }

    public ReporteEquidad equidad(ContextoUsuario ctx, YearMonth desde, YearMonth hasta, Long sucursalId) {
        YearMonth hoy = YearMonth.now(ZONA);
        YearMonth d = desde == null ? hoy : desde;
        YearMonth h = hasta == null ? d : hasta;
        if (h.isBefore(d)) {
            throw new ReglaNegocioException("El mes final no puede ser anterior al inicial");
        }
        if (d.plusMonths(MAXIMO_MESES - 1L).isBefore(h)) {
            throw new ReglaNegocioException("El período admite hasta " + MAXIMO_MESES + " meses");
        }
        Long filtro = ctx.esAdministrador() ? sucursalId : ctx.sucursalId();

        List<TurnoPublicado> turnos = fuentes.turnosPublicados(d, h).stream()
                .filter(t -> filtro == null || Objects.equals(t.sucursalId(), filtro)).toList();
        List<ReemplazoAprobado> reemplazos = fuentes.reemplazosAprobados(d, h).stream()
                .filter(r -> filtro == null || Objects.equals(r.sucursalId(), filtro)
                        || Objects.equals(r.sucursalReemplazanteId(), filtro)).toList();
        Map<Long, List<Cuota>> cuotas = new LinkedHashMap<>();
        turnos.stream().map(TurnoPublicado::propuestaId).filter(Objects::nonNull).distinct().forEach(id -> {
            try {
                cuotas.put(id, fuentes.cuotas(id));
            } catch (RecursoNoEncontradoException e) {
                cuotas.put(id, List.of());
            }
        });
        Resultado r = CalculadoraEquidad.calcular(new Entrada(d, h, turnos, reemplazos, cuotas, fuentes.directorio(),
                fuentes.sucursales(), fuentes.equipos()));
        int meses = r.porMes().size();
        return new ReporteEquidad(d, h, meses, filtro, OffsetDateTime.now(ZONA), r.consolidado(), r.sucursales(),
                r.personas(), r.porMes(), r.avisos());
    }
}
