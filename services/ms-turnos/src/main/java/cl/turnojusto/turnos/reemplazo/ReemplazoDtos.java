package cl.turnojusto.turnos.reemplazo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/** Objetos de entrada y salida de la API de reemplazos. */
public final class ReemplazoDtos {

    private ReemplazoDtos() {
    }

    /** Pedir que otra persona cubra un turno publicado. */
    public record SolicitudRequest(
            @NotNull(message = "Elige el turno") Long asignacionId,
            @NotNull(message = "Elige quién te reemplaza") Long reemplazanteId,
            @NotBlank(message = "Indica el motivo") @Size(max = 200, message = "El motivo admite 200 caracteres") String motivo) {
    }

    /**
     * Decisión de un coordinador. {@code lado} es opcional: si se omite se usa el lado pendiente
     * que le corresponde (primero destino). {@code version} evita pisar una decisión simultánea.
     */
    public record DecisionRequest(@Size(max = 300, message = "El comentario admite 300 caracteres") String comentario,
                                  Reemplazo.Lado lado, Long version) {
    }

    /**
     * Rechazo de un coordinador: el motivo es obligatorio (CP-29). Se valida al recibir la solicitud,
     * así un rechazo sin motivo responde 400 y la solicitud sigue abierta sin tocar la base de datos.
     */
    public record RechazoRequest(
            @NotBlank(message = "Indica el motivo del rechazo")
            @Size(max = 300, message = "El comentario admite 300 caracteres") String comentario,
            Reemplazo.Lado lado, Long version) {

        DecisionRequest comoDecision() {
            return new DecisionRequest(comentario, lado, version);
        }
    }

    public record ReemplazoResponse(
            Long id, String estado, String tipo, String motivo,
            Long asignacionId, LocalDate fecha, String turno, String horaInicio, String horaFin, Long equipoId,
            Long sucursalId, Long solicitanteId, Long reemplazanteId, Long sucursalReemplazanteId,
            String decisionDestino, Long destinoCoordinadorId, OffsetDateTime destinoDecididoEn, String destinoComentario,
            String decisionOrigen, Long origenCoordinadorId, OffsetDateTime origenDecididoEn, String origenComentario,
            OffsetDateTime creadoEn, Long version,
            /** Lado que el usuario actual puede decidir ahora, o {@code null}. */
            Reemplazo.Lado puedoDecidir,
            boolean puedoCancelar) {
    }

    /** Reemplazo aprobado, para reportes de equidad (ms-reportes). */
    public record AprobadoResponse(Long asignacionId, Long solicitanteId, Long reemplazanteId, String tipo,
                                   Long sucursalId, Long sucursalReemplazanteId) {
    }
}
