package cl.turnojusto.asignacion.propuesta;

import cl.turnojusto.asignacion.propuesta.PropuestaDtos.EdicionRequest;
import cl.turnojusto.asignacion.propuesta.PropuestaDtos.GenerarRequest;
import cl.turnojusto.asignacion.propuesta.PropuestaDtos.PropuestaResponse;
import cl.turnojusto.asignacion.seguridad.ContextoActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** API REST de propuestas de turnos: {@code /api/v1/propuestas}. Solo Administrador y Coordinador. */
@RestController
@RequestMapping("/api/v1/propuestas")
@Tag(name = "Propuestas", description = "Generación automática equitativa del calendario mensual (F8)")
@SecurityRequirement(name = "entra")
@PreAuthorize("hasAnyRole('ADMINISTRADOR','COORDINADOR')")
public class PropuestaController {

    private final PropuestaService servicio;

    public PropuestaController(PropuestaService servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    @Operation(summary = "Generar la propuesta del mes de un equipo (descarta la anterior sin publicar)")
    public ResponseEntity<PropuestaResponse> generar(@Valid @RequestBody GenerarRequest req) {
        PropuestaResponse p = servicio.generar(ContextoActual.obtener(), req.equipoId(), req.anio(), req.mes());
        return ResponseEntity.created(URI.create("/api/v1/propuestas/" + p.id())).body(p);
    }

    @GetMapping
    @Operation(summary = "Propuesta más reciente de un equipo y mes (204 si no hay)")
    public ResponseEntity<PropuestaResponse> vigente(@RequestParam Long equipoId, @RequestParam int anio,
                                                     @RequestParam int mes) {
        return servicio.vigente(ContextoActual.obtener(), equipoId, anio, mes)
                .map(ResponseEntity::ok).orElse(ResponseEntity.noContent().build());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Ver una propuesta con sus cuotas, asignaciones y excepciones")
    public PropuestaResponse obtener(@PathVariable Long id) {
        return servicio.obtener(ContextoActual.obtener(), id);
    }

    @PutMapping("/{id}/detalles/{detalleId}")
    @Operation(summary = "Cambiar a la persona de un turno antes de publicar")
    public PropuestaResponse editar(@PathVariable Long id, @PathVariable Long detalleId,
                                    @Valid @RequestBody EdicionRequest req) {
        return servicio.editar(ContextoActual.obtener(), id, detalleId, req.empleadoId());
    }

    @PostMapping("/{id}/publicar")
    @Operation(summary = "Publicar la propuesta como calendario del mes en ms-turnos")
    public PropuestaResponse publicar(@PathVariable Long id) {
        return servicio.publicar(ContextoActual.obtener(), id);
    }

    @PostMapping("/{id}/descartar")
    @Operation(summary = "Descartar la propuesta")
    public PropuestaResponse descartar(@PathVariable Long id) {
        return servicio.descartar(ContextoActual.obtener(), id);
    }
}
