package cl.turnojusto.asignacion.propuesta;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Objetos de entrada y salida de la API de propuestas. */
public final class PropuestaDtos {

    private PropuestaDtos() {
    }

    /** Pedido de generación de la propuesta de un equipo para un mes. */
    public record GenerarRequest(
            @NotNull(message = "El equipo es obligatorio") Long equipoId,
            @NotNull(message = "El año es obligatorio") @Min(value = 2024, message = "Año fuera de rango")
            @Max(value = 2100, message = "Año fuera de rango") Integer anio,
            @NotNull(message = "El mes es obligatorio") @Min(value = 1, message = "El mes va de 1 a 12")
            @Max(value = 12, message = "El mes va de 1 a 12") Integer mes) {
    }

    /** Cambio manual de la persona de un turno. */
    public record EdicionRequest(@NotNull(message = "Elige a la persona") Long empleadoId) {
    }

    public record CuotaResponse(Long empleadoId, int capacidad, double cuotaEsperada, int asignados,
                                double deficitPrevio, double desviacion) {
    }

    public record DetalleResponse(Long id, Long configTurnoId, LocalDate fecha, Long empleadoId, boolean esExcepcion,
                                  String motivoExcepcion, boolean editadoManual, Long empleadoOriginalId) {
    }

    public record ExcepcionResponse(Long configTurnoId, LocalDate fecha, String tipo, Long empleadoId, int cupos,
                                    String motivo) {
    }

    public record PropuestaResponse(Long id, Long equipoId, Long sucursalId, int anio, int mes, String estado,
                                    int totalTurnosPersona, int sumaCapacidad, double desviacionMaxima,
                                    double pctExcepciones, Long duracionMs, int turnosOmitidos, Long calendarioId,
                                    OffsetDateTime generadaEn, OffsetDateTime publicadaEn, Long version,
                                    boolean cumpleCriterio, List<CuotaResponse> cuotas,
                                    List<DetalleResponse> detalles, List<ExcepcionResponse> excepciones) {

        static PropuestaResponse de(Propuesta p) {
            return new PropuestaResponse(p.getId(), p.getEquipoId(), p.getSucursalId(), p.getAnio(), p.getMes(),
                    p.getEstado(), p.getTotalTurnosPersona(), p.getSumaCapacidad(), p.getDesviacionMaxima(),
                    p.getPctExcepciones(), p.getDuracionMs(), p.getTurnosOmitidos(), p.getCalendarioId(),
                    p.getGeneradaEn(), p.getPublicadaEn(), p.getVersion(),
                    p.getDesviacionMaxima() <= 1.0 + 1e-9 && p.getPctExcepciones() <= 5.0 + 1e-9,
                    p.getCuotas().stream().map(c -> new CuotaResponse(c.getEmpleadoId(), c.getCapacidad(),
                            c.getCuotaEsperada(), c.getTurnosAsignados(), c.getDeficitPrevio(), c.getDesviacion()))
                            .toList(),
                    p.getDetalles().stream().map(d -> new DetalleResponse(d.getId(), d.getConfigTurnoId(),
                            d.getFecha(), d.getEmpleadoId(), d.getEsExcepcion(), d.getMotivoExcepcion(),
                            d.getEditadoManual(), d.getEmpleadoOriginalId())).toList(),
                    p.getExcepciones().stream().map(e -> new ExcepcionResponse(e.getConfigTurnoId(), e.getFecha(),
                            e.getTipo(), e.getEmpleadoId(), e.getCupos(), e.getMotivo())).toList());
        }
    }
}
