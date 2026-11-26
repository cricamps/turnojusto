package cl.turnojusto.organizacion.feriado;

import cl.turnojusto.organizacion.feriado.FeriadoDtos.DiaEspecialRequest;
import cl.turnojusto.organizacion.feriado.FeriadoDtos.FeriadoResponse;
import cl.turnojusto.organizacion.seguridad.ContextoActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** API REST de feriados y días especiales: {@code /api/v1/feriados}. */
@RestController
@RequestMapping("/api/v1/feriados")
@Tag(name = "Feriados", description = "Feriados nacionales, regionales y días especiales de cada sucursal (F6)")
@SecurityRequirement(name = "entra")
public class FeriadoController {

    private final FeriadoService servicio;

    public FeriadoController(FeriadoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Feriados que aplican a una sucursal en un rango (por defecto, el año en curso)")
    public List<FeriadoResponse> listar(@RequestParam(required = false) Long sucursalId,
                                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return servicio.listar(ContextoActual.obtener(), sucursalId, desde, hasta);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','COORDINADOR')")
    @Operation(summary = "Registrar un día especial de una sucursal")
    public ResponseEntity<FeriadoResponse> crear(@Valid @RequestBody DiaEspecialRequest req) {
        FeriadoResponse creado = servicio.crearDiaEspecial(ContextoActual.obtener(), req);
        return ResponseEntity.created(URI.create("/api/v1/feriados/" + creado.id())).body(creado);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','COORDINADOR')")
    @Operation(summary = "Eliminar un día especial")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        servicio.eliminar(ContextoActual.obtener(), id);
        return ResponseEntity.noContent().build();
    }
}
