package cl.turnojusto.asignacion.propuesta;

import jakarta.persistence.Column;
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

/** Excepción al criterio de equidad, con su causa (ASG.PROPUESTA_EXCEPCION). */
@Entity
@Table(name = "PROPUESTA_EXCEPCION")
public class PropuestaExcepcion {

    @Id
    // O-8 (S8): identificadores desde una secuencia que reserva 50 por viaje, para que Hibernate
    // inserte por lotes; con IDENTITY cada fila era un viaje AWS → Oracle Cloud (D-16)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "seq-propuesta-excepcion")
    @SequenceGenerator(name = "seq-propuesta-excepcion", sequenceName = "SEQ_PROPUESTA_EXCEPCION", allocationSize = 50)
    @Column(name = "EXCEPCION_ID")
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

    @Column(name = "TIPO", nullable = false, updatable = false, length = 20)
    private String tipo;

    @Column(name = "EMPLEADO_ID", updatable = false)
    private Long empleadoId;

    @Column(name = "CUPOS", nullable = false, updatable = false)
    private Integer cupos;

    @Column(name = "MOTIVO", nullable = false, updatable = false, length = 200)
    private String motivo;

    protected PropuestaExcepcion() {
        // Requerido por JPA
    }

    public PropuestaExcepcion(Long empresaId, Long configTurnoId, LocalDate fecha, String tipo, Long empleadoId,
                              int cupos, String motivo) {
        this.empresaId = empresaId;
        this.configTurnoId = configTurnoId;
        this.fecha = fecha;
        this.tipo = tipo;
        this.empleadoId = empleadoId;
        this.cupos = cupos;
        this.motivo = motivo;
    }

    void asignarPropuesta(Propuesta propuesta) {
        this.propuesta = propuesta;
    }

    public Long getConfigTurnoId() {
        return configTurnoId;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public String getTipo() {
        return tipo;
    }

    public Long getEmpleadoId() {
        return empleadoId;
    }

    public Integer getCupos() {
        return cupos;
    }

    public String getMotivo() {
        return motivo;
    }
}
