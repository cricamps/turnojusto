package cl.turnojusto.reportes.reporte;

import cl.turnojusto.reportes.reporte.ReporteDtos.ReporteEquidad;
import cl.turnojusto.reportes.seguridad.ContextoActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.YearMonth;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** API REST de reportes: {@code /api/v1/reportes} (F11). Solo Administrador y Coordinador. */
@RestController
@RequestMapping("/api/v1/reportes")
@Tag(name = "Reportes", description = "Acumulado y promedio mensual por persona, sucursal y empresa; exportación a Excel (F11)")
@SecurityRequirement(name = "entra")
@PreAuthorize("hasAnyRole('ADMINISTRADOR','COORDINADOR')")
public class ReporteController {

    static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ReporteService servicio;
    private final ExportadorExcel exportador;

    public ReporteController(ReporteService servicio, ExportadorExcel exportador) {
        this.servicio = servicio;
        this.exportador = exportador;
    }

    @GetMapping("/equidad")
    @Operation(summary = "Reporte de equidad de un rango de meses (AAAA-MM); el Administrador puede filtrar por sucursal")
    public ReporteEquidad equidad(@RequestParam(required = false) YearMonth desde,
                                  @RequestParam(required = false) YearMonth hasta,
                                  @RequestParam(required = false) Long sucursalId) {
        return servicio.equidad(ContextoActual.obtener(), desde, hasta, sucursalId);
    }

    @GetMapping("/equidad/excel")
    @Operation(summary = "El mismo reporte en Excel (.xlsx)")
    public ResponseEntity<byte[]> excel(@RequestParam(required = false) YearMonth desde,
                                        @RequestParam(required = false) YearMonth hasta,
                                        @RequestParam(required = false) Long sucursalId) {
        ReporteEquidad r = servicio.equidad(ContextoActual.obtener(), desde, hasta, sucursalId);
        String nombre = "TurnoJusto_equidad_" + r.desde() + (r.desde().equals(r.hasta()) ? "" : "_" + r.hasta())
                + ".xlsx";
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(nombre).build().toString())
                .header(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION)
                .body(exportador.exportar(r));
    }
}
