package cl.turnojusto.turnos.calendario;

import cl.turnojusto.turnos.comun.Auditoria;
import cl.turnojusto.turnos.comun.BooleanoNumerico;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

/** Persona asignada a un turno en una fecha de un calendario publicado (TUR.ASIGNACION_TURNO). */
@Entity
@Table(name = "ASIGNACION_TURNO")
public class AsignacionTurno extends Auditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ASIGNACION_TURNO_ID")
    private Long id;

    @Column(name = "EMPRESA_ID", nullable = false, updatable = false)
    private Long empresaId;

    @Column(name = "SUCURSAL_ID", nullable = false, updatable = false)
    private Long sucursalId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "CALENDARIO_ID", nullable = false, updatable = false)
    private Calendario calendario;

    @Column(name = "CONFIG_TURNO_ID", nullable = false, updatable = false)
    private Long configTurnoId;

    @Column(name = "FECHA", nullable = false, updatable = false)
    private LocalDate fecha;

    @Column(name = "EMPLEADO_ID", nullable = false, updatable = false)
    private Long empleadoId;

    @Column(name = "EMPLEADO_EFECTIVO_ID")
    private Long empleadoEfectivoId;

    @Column(name = "ESTADO", nullable = false, length = 12)
    private String estado = "ASIGNADO";

    @Convert(converter = BooleanoNumerico.class)
    @Column(name = "ES_EXCEPCION", nullable = false)
    private Boolean esExcepcion = false;

    @Column(name = "MOTIVO_EXCEPCION", length = 200)
    private String motivoExcepcion;

    protected AsignacionTurno() {
        // Requerido por JPA
    }

    public AsignacionTurno(Long empresaId, Long sucursalId, Long configTurnoId, LocalDate fecha, Long empleadoId,
                           boolean esExcepcion, String motivoExcepcion) {
        this.empresaId = empresaId;
        this.sucursalId = sucursalId;
        this.configTurnoId = configTurnoId;
        this.fecha = fecha;
        this.empleadoId = empleadoId;
        this.esExcepcion = esExcepcion;
        this.motivoExcepcion = motivoExcepcion;
    }

    void asignarCalendario(Calendario calendario) {
        this.calendario = calendario;
    }

    public Long getId() {
        return id;
    }

    public Calendario getCalendario() {
        return calendario;
    }

    public Long getConfigTurnoId() {
        return configTurnoId;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public Long getEmpleadoId() {
        return empleadoId;
    }

    public Long getEmpleadoEfectivoId() {
        return empleadoEfectivoId;
    }

    public String getEstado() {
        return estado;
    }

    public Boolean getEsExcepcion() {
        return esExcepcion;
    }

    public String getMotivoExcepcion() {
        return motivoExcepcion;
    }
}
