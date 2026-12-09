package cl.turnojusto.asignacion.propuesta;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.Objects;

/** Persona propuesta para un turno y fecha (ASG.PROPUESTA_DETALLE). */
@Entity
@Table(name = "PROPUESTA_DETALLE")
public class PropuestaDetalle {

    @Id
    // O-8 (S8): identificadores desde una secuencia que reserva 50 por viaje, para que Hibernate
    // inserte por lotes; con IDENTITY cada fila era un viaje AWS → Oracle Cloud (D-16)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "seq-propuesta-detalle")
    @SequenceGenerator(name = "seq-propuesta-detalle", sequenceName = "SEQ_PROPUESTA_DETALLE", allocationSize = 50)
    @Column(name = "DETALLE_ID")
    private Long id;

    @Column(name = "EMPRESA_ID", nullable = false, updatable = false)
    private Long empresaId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "PROPUESTA_ID", nullable = false, updatable = false)
    private Propuesta propuesta;

    @Column(name = "CONFIG_TURNO_ID", nullable = false, updatable = false)
    private Long configTurnoId;

    @Column(name = "FECHA", nullable = false, updatable = false)
    private LocalDate fecha;

    @Column(name = "EMPLEADO_ID", nullable = false)
    private Long empleadoId;

    @Convert(converter = BooleanoNumerico.class)
    @Column(name = "ES_EXCEPCION", nullable = false)
    private Boolean esExcepcion = false;

    @Column(name = "MOTIVO_EXCEPCION", length = 200)
    private String motivoExcepcion;

    @Convert(converter = BooleanoNumerico.class)
    @Column(name = "EDITADO_MANUAL", nullable = false)
    private Boolean editadoManual = false;

    @Column(name = "EMPLEADO_ORIGINAL_ID")
    private Long empleadoOriginalId;

    protected PropuestaDetalle() {
        // Requerido por JPA
    }

    public PropuestaDetalle(Long empresaId, Long configTurnoId, LocalDate fecha, Long empleadoId, boolean esExcepcion,
                            String motivoExcepcion) {
        this.empresaId = empresaId;
        this.configTurnoId = configTurnoId;
        this.fecha = fecha;
        this.empleadoId = empleadoId;
        this.esExcepcion = esExcepcion;
        this.motivoExcepcion = motivoExcepcion;
    }

    void asignarPropuesta(Propuesta propuesta) {
        this.propuesta = propuesta;
    }

    /**
     * Cambio manual del coordinador. Se recuerda a quien propuso el algoritmo; si se vuelve a
     * elegir a esa persona, el detalle deja de figurar como editado.
     */
    void reemplazarPor(Long nuevoEmpleadoId) {
        Long original = empleadoOriginalId != null ? empleadoOriginalId : empleadoId;
        this.empleadoId = nuevoEmpleadoId;
        if (Objects.equals(original, nuevoEmpleadoId)) {
            this.empleadoOriginalId = null;
            this.editadoManual = false;
        } else {
            this.empleadoOriginalId = original;
            this.editadoManual = true;
            this.esExcepcion = false;
            this.motivoExcepcion = null;
        }
    }

    public Long getId() {
        return id;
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

    public Boolean getEsExcepcion() {
        return esExcepcion;
    }

    public String getMotivoExcepcion() {
        return motivoExcepcion;
    }

    public Boolean getEditadoManual() {
        return editadoManual;
    }

    public Long getEmpleadoOriginalId() {
        return empleadoOriginalId;
    }

    void setIdParaPruebas(Long id) {
        this.id = id;
    }
}
