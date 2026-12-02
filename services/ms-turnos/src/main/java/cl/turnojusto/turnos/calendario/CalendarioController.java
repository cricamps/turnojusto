package cl.turnojusto.turnos.calendario;

import cl.turnojusto.turnos.calendario.CalendarioDtos.AsignacionResponse;
import cl.turnojusto.turnos.calendario.CalendarioDtos.CalendarioResponse;
import cl.turnojusto.turnos.calendario.CalendarioDtos.HistorialResponse;
import cl.turnojusto.turnos.calendario.CalendarioDtos.MiTurnoResponse;
import cl.turnojusto.turnos.calendario.CalendarioDtos.PublicacionRequest;
import cl.turnojusto.turnos.calendario.CalendarioDtos.PublicacionResponse;
import cl.turnojusto.turnos.calendario.CalendarioDtos.ReasignacionRequest;
import cl.turnojusto.turnos.calendario.CalendarioDtos.TurnoPublicadoResponse;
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

/** API REST de calendarios publicados: {@code /api/v1/calendarios}. */
@RestController
@RequestMapping("/api/v1/calendarios")
@Tag(name = "Calendarios", description = "Calendario mensual publicado, su historial y Mis turnos")
@SecurityRequirement(name = "entra")
public class CalendarioController {

    private final CalendarioService servicio;

    public CalendarioController(CalendarioService servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','COORDINADOR')")
    @Operation(summary = "Publicar el calendario del mes (lo llama ms-asignacion al publicar una propuesta)")
    public ResponseEntity<PublicacionResponse> publicar(@Valid @RequestBody PublicacionRequest req) {
        PublicacionResponse r = servicio.publicar(ContextoActual.obtener(), req);
        return ResponseEntity.created(URI.create("/api/v1/calendarios/" + r.id())).body(r);
    }

    @GetMapping
    @Operation(summary = "Calendario publicado de un equipo y mes (204 si aún no se publica)")
    public ResponseEntity<CalendarioResponse> publicado(@RequestParam Long equipoId, @RequestParam int anio,
                                                        @RequestParam int mes) {
        return servicio.publicado(ContextoActual.obtener(), equipoId, anio, mes)
                .map(ResponseEntity::ok).orElse(ResponseEntity.noContent().build());
    }

    @GetMapping("/publicados")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','COORDINADOR')")
    @Operation(summary = "Turnos publicados de un rango de meses (base de los reportes de equidad)")
    public List<TurnoPublicadoResponse> publicados(@RequestParam YearMonth desde, @RequestParam YearMonth hasta) {
        return servicio.publicadosEntre(ContextoActual.obtener(), desde, hasta);
    }

    @GetMapping("/historial")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','COORDINADOR')")
    @Operation(summary = "Historial de publicaciones y cambios manuales de un equipo y mes")
    public List<HistorialResponse> historial(@RequestParam Long equipoId, @RequestParam int anio,
                                             @RequestParam int mes) {
        return servicio.historial(ContextoActual.obtener(), equipoId, anio, mes);
    }

    @PostMapping("/asignaciones/{id}/reasignar")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','COORDINADOR')")
    @Operation(summary = "Asignar a otra persona del equipo un turno liberado por un traslado o una desactivación (publica TurnoReasignado)")
    public AsignacionResponse reasignar(@PathVariable Long id, @Valid @RequestBody ReasignacionRequest req) {
        return servicio.reasignar(ContextoActual.obtener(), id, req.empleadoId());
    }

    @GetMapping("/mis-turnos")
    @Operation(summary = "Mis turnos publicados de un mes")
    public List<MiTurnoResponse> misTurnos(@RequestParam int anio, @RequestParam int mes) {
        return servicio.misTurnos(ContextoActual.obtener(), anio, mes);
    }
}
