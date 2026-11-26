package cl.turnojusto.turnos.configuracion;

import cl.turnojusto.turnos.configuracion.ConfigTurnoDtos.ConfigTurnoRequest;
import cl.turnojusto.turnos.configuracion.ConfigTurnoDtos.ConfigTurnoResponse;
import cl.turnojusto.turnos.configuracion.ConfigTurnoDtos.FinVigenciaRequest;
import cl.turnojusto.turnos.seguridad.ContextoActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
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

/** API REST de configuración de turnos: {@code /api/v1/turnos/config}. Administrador y Coordinador. */
@RestController
@RequestMapping("/api/v1/turnos/config")
@Tag(name = "Configuración de turnos", description = "Día, horario y personas por turno de cada equipo (F5)")
@SecurityRequirement(name = "entra")
@PreAuthorize("hasAnyRole('ADMINISTRADOR','COORDINADOR')")
public class ConfigTurnoController {

    private final ConfigTurnoService servicio;

    public ConfigTurnoController(ConfigTurnoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Listar los turnos de un equipo (o de todos los equipos visibles)")
    public List<ConfigTurnoResponse> listar(@RequestParam(required = false) Long equipoId) {
        return servicio.listar(ContextoActual.obtener(), equipoId);
    }

    @PostMapping
    @Operation(summary = "Crear un turno")
    public ResponseEntity<ConfigTurnoResponse> crear(@Valid @RequestBody ConfigTurnoRequest req) {
        ConfigTurnoResponse creado = servicio.crear(ContextoActual.obtener(), req);
        return ResponseEntity.created(URI.create("/api/v1/turnos/config/" + creado.id())).body(creado);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Editar un turno que aún no se usa en un calendario publicado")
    public ConfigTurnoResponse actualizar(@PathVariable Long id, @Valid @RequestBody ConfigTurnoRequest req) {
        return servicio.actualizar(ContextoActual.obtener(), id, req);
    }

    @PostMapping("/{id}/finalizar")
    @Operation(summary = "Terminar la vigencia de un turno")
    public ConfigTurnoResponse finalizar(@PathVariable Long id, @Valid @RequestBody FinVigenciaRequest req) {
        return servicio.finalizarVigencia(ContextoActual.obtener(), id, req.vigenteHasta());
    }

    @PostMapping("/{id}/desactivar")
    @Operation(summary = "Desactivar un turno")
    public ConfigTurnoResponse desactivar(@PathVariable Long id) {
        return servicio.cambiarEstado(ContextoActual.obtener(), id, false);
    }

    @PostMapping("/{id}/activar")
    @Operation(summary = "Volver a activar un turno")
    public ConfigTurnoResponse activar(@PathVariable Long id) {
        return servicio.cambiarEstado(ContextoActual.obtener(), id, true);
    }
}
