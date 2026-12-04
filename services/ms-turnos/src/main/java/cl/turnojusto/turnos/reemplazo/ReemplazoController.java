package cl.turnojusto.turnos.reemplazo;

import cl.turnojusto.turnos.reemplazo.ReemplazoDtos.AprobadoResponse;
import cl.turnojusto.turnos.reemplazo.ReemplazoDtos.DecisionRequest;
import cl.turnojusto.turnos.reemplazo.ReemplazoDtos.RechazoRequest;
import cl.turnojusto.turnos.reemplazo.ReemplazoDtos.ReemplazoResponse;
import cl.turnojusto.turnos.reemplazo.ReemplazoDtos.SolicitudRequest;
import cl.turnojusto.turnos.seguridad.ContextoActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.YearMonth;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** API REST de reemplazos con doble aprobación: {@code /api/v1/reemplazos} (F10). */
@RestController
@RequestMapping("/api/v1/reemplazos")
@Tag(name = "Reemplazos", description = "Solicitud, doble aprobación y registro de quién cubrió cada turno (F10)")
@SecurityRequirement(name = "entra")
public class ReemplazoController {

    private final ReemplazoService servicio;

    public ReemplazoController(ReemplazoService servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    @Operation(summary = "Pedir que otra persona cubra uno de mis turnos publicados")
    public ResponseEntity<ReemplazoResponse> solicitar(@Valid @RequestBody SolicitudRequest req) {
        ReemplazoResponse r = servicio.solicitar(ContextoActual.obtener(), req);
        return ResponseEntity.created(URI.create("/api/v1/reemplazos/" + r.id())).body(r);
    }

    @GetMapping
    @Operation(summary = "Solicitudes visibles (bandeja=true: solo las que puedo decidir ahora)")
    public List<ReemplazoResponse> listar(@RequestParam(defaultValue = "false") boolean bandeja,
                                          @RequestParam(required = false) String estado) {
        return servicio.listar(ContextoActual.obtener(), bandeja, estado);
    }

    @GetMapping("/aprobados")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','COORDINADOR')")
    @Operation(summary = "Reemplazos aprobados de un rango de meses (reportes de equidad)")
    public List<AprobadoResponse> aprobados(@RequestParam YearMonth desde, @RequestParam YearMonth hasta) {
        return servicio.aprobados(ContextoActual.obtener(), desde, hasta);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Ver una solicitud")
    public ReemplazoResponse obtener(@PathVariable Long id) {
        return servicio.obtener(ContextoActual.obtener(), id);
    }

    @PostMapping("/{id}/aprobar")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','COORDINADOR')")
    @Operation(summary = "Aprobar el lado que me corresponde (destino u origen)")
    public ReemplazoResponse aprobar(@PathVariable Long id, @Valid @RequestBody(required = false) DecisionRequest req) {
        return servicio.decidir(ContextoActual.obtener(), id, true, req);
    }

    @PostMapping("/{id}/rechazar")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','COORDINADOR')")
    @Operation(summary = "Rechazar con motivo obligatorio; el turno queda con quien lo pidió")
    public ReemplazoResponse rechazar(@PathVariable Long id, @Valid @RequestBody RechazoRequest req) {
        return servicio.decidir(ContextoActual.obtener(), id, false, req.comoDecision());
    }

    @PostMapping("/{id}/cancelar")
    @Operation(summary = "Retirar mi solicitud mientras siga abierta")
    public ReemplazoResponse cancelar(@PathVariable Long id) {
        return servicio.cancelar(ContextoActual.obtener(), id);
    }
}
