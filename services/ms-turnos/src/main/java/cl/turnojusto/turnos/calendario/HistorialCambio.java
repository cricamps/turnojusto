package cl.turnojusto.turnos.calendario;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Auditoría de cambios sobre calendarios y asignaciones (TUR.HISTORIAL_CAMBIO). */
@Entity
@Table(name = "HISTORIAL_CAMBIO")
public class HistorialCambio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "HISTORIAL_ID")
    private Long id;

    @Column(name = "EMPRESA_ID", nullable = false, updatable = false)
    private Long empresaId;

    @Column(name = "SUCURSAL_ID", nullable = false, updatable = false)
    private Long sucursalId;

    @Column(name = "CALENDARIO_ID", nullable = false, updatable = false)
    private Long calendarioId;

    @Column(name = "ASIGNACION_TURNO_ID", updatable = false)
    private Long asignacionTurnoId;

    @Column(name = "TIPO_CAMBIO", nullable = false, updatable = false, length = 20)
    private String tipoCambio;

    @Lob
    @Column(name = "VALOR_ANTERIOR", updatable = false)
    private String valorAnterior;

    @Lob
    @Column(name = "VALOR_NUEVO", updatable = false)
    private String valorNuevo;

    @Column(name = "REALIZADO_POR", nullable = false, updatable = false, length = 36)
    private String realizadoPor;

    @Column(name = "REALIZADO_EN", nullable = false, updatable = false)
    private OffsetDateTime realizadoEn;

    protected HistorialCambio() {
        // Requerido por JPA
    }

    public HistorialCambio(Calendario c, Long asignacionTurnoId, String tipoCambio, String valorAnterior,
                           String valorNuevo, String realizadoPor) {
        this.empresaId = c.getEmpresaId();
        this.sucursalId = c.getSucursalId();
        this.calendarioId = c.getId();
        this.asignacionTurnoId = asignacionTurnoId;
        this.tipoCambio = tipoCambio;
        this.valorAnterior = valorAnterior;
        this.valorNuevo = valorNuevo;
        this.realizadoPor = realizadoPor;
    }

    @PrePersist
    void alCrear() {
        realizadoEn = OffsetDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getCalendarioId() {
        return calendarioId;
    }

    public Long getAsignacionTurnoId() {
        return asignacionTurnoId;
    }

    public String getTipoCambio() {
        return tipoCambio;
    }

    public String getValorAnterior() {
        return valorAnterior;
    }

    public String getValorNuevo() {
        return valorNuevo;
    }

    public String getRealizadoPor() {
        return realizadoPor;
    }

    public OffsetDateTime getRealizadoEn() {
        return realizadoEn;
    }
}
