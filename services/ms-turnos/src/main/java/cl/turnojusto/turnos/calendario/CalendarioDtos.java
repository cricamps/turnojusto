package cl.turnojusto.turnos.calendario;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Objetos de entrada y salida de la API de calendarios. */
public final class CalendarioDtos {

    private CalendarioDtos() {
    }

    /** Publicación de una propuesta de ms-asignacion como calendario del mes. */
    public record PublicacionRequest(
            @NotNull Long equipoId,
            @NotNull @Min(2024) @Max(2100) Integer anio,
            @NotNull @Min(1) @Max(12) Integer mes,
            Long propuestaId,
            @NotEmpty(message = "El calendario no tiene asignaciones") @Size(max = 2000) List<@Valid AsignacionRequest> asignaciones) {
    }

    public record AsignacionRequest(@NotNull Long configTurnoId, @NotNull LocalDate fecha, @NotNull Long empleadoId,
                                    Boolean esExcepcion, @Size(max = 200) String motivoExcepcion,
                                    Long empleadoOriginalId) {
    }

    public record ReasignacionRequest(@NotNull Long empleadoId) {
    }

    public record PublicacionResponse(Long id, int version) {
    }

    public record AsignacionResponse(Long id, Long configTurnoId, String turno, String horaInicio, String horaFin,
                                     LocalDate fecha, Long empleadoId, Long empleadoEfectivoId, String estado,
                                     boolean esExcepcion, String motivoExcepcion) {
    }

    public record CalendarioResponse(Long id, Long equipoId, Long sucursalId, int anio, int mes, int version,
                                     String estado, Long propuestaId, OffsetDateTime publicadoEn,
                                     List<AsignacionResponse> asignaciones) {
    }

    /** Turno de "Mis turnos". */
    public record MiTurnoResponse(Long asignacionId, LocalDate fecha, String turno, String horaInicio, String horaFin,
                                  Long equipoId, Long sucursalId, String estado, boolean cubroUnReemplazo) {
    }

    public record HistorialResponse(Long id, Long calendarioId, Long asignacionTurnoId, String tipoCambio,
                                    String valorAnterior, String valorNuevo, String realizadoPor,
                                    OffsetDateTime realizadoEn) {
    }

    /** Turno publicado en forma plana, para reportes (F11). {@code cubiertoPor} suma la equidad. */
    public record TurnoPublicadoResponse(Long asignacionId, Long calendarioId, Long propuestaId, Long equipoId,
                                         Long sucursalId, LocalDate fecha, Long configTurnoId, Long empleadoId,
                                         Long cubiertoPor, String estado, boolean esExcepcion) {
    }
}
