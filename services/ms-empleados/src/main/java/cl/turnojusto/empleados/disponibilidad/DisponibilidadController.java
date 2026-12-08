package cl.turnojusto.empleados.disponibilidad;

import cl.turnojusto.empleados.disponibilidad.DisponibilidadDtos.DisponibilidadRequest;
import cl.turnojusto.empleados.disponibilidad.DisponibilidadDtos.DisponibilidadResponse;
import cl.turnojusto.empleados.disponibilidad.DisponibilidadDtos.NoDisponiblesResponse;
import cl.turnojusto.empleados.seguridad.ContextoActual;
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

/** API REST de disponibilidad (F7) bajo {@code /api/v1/empleados}. */
@RestController
@RequestMapping("/api/v1/empleados")
@Tag(name = "Disponibilidad", description = "Fechas en que un empleado no puede cubrir turnos (F7)")
@SecurityRequirement(name = "entra")
public class DisponibilidadController {

    private final DisponibilidadService servicio;

    public DisponibilidadController(DisponibilidadService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/disponibilidad")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','COORDINADOR')")
    @Operation(summary = "Restricciones de los integrantes de un equipo en un rango (lo usa ms-asignacion)")
    public List<DisponibilidadResponse> delEquipo(@RequestParam Long equipoId,
                                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return servicio.delEquipo(ContextoActual.obtener(), equipoId, desde, hasta);
    }

    @GetMapping("/disponibilidad/no-disponibles")
    @Operation(summary = "Quiénes de la empresa no pueden cubrir turnos en una fecha (CP-30; sin tipo ni motivo)")
    public NoDisponiblesResponse noDisponibles(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return new NoDisponiblesResponse(fecha, servicio.noDisponibles(ContextoActual.obtener(), fecha));
    }

    @GetMapping("/{id}/disponibilidad")
    @Operation(summary = "Restricciones de disponibilidad de un empleado")
    public List<DisponibilidadResponse> listar(@PathVariable Long id) {
        return servicio.listar(ContextoActual.obtener(), id);
    }

    @PostMapping("/{id}/disponibilidad")
    @Operation(summary = "Registrar fechas en que el empleado no puede cubrir turnos")
    public ResponseEntity<DisponibilidadResponse> registrar(@PathVariable Long id,
                                                            @Valid @RequestBody DisponibilidadRequest req) {
        DisponibilidadResponse r = servicio.registrar(ContextoActual.obtener(), id, req);
        return ResponseEntity.created(URI.create("/api/v1/empleados/" + id + "/disponibilidad/" + r.id())).body(r);
    }

    @DeleteMapping("/{id}/disponibilidad/{restriccionId}")
    @Operation(summary = "Eliminar una restricción")
    public ResponseEntity<Void> eliminar(@PathVariable Long id, @PathVariable Long restriccionId) {
        servicio.eliminar(ContextoActual.obtener(), id, restriccionId);
        return ResponseEntity.noContent().build();
    }
}
