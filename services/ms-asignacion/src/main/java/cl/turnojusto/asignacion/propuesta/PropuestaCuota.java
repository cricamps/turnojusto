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

/** Equidad de una persona en la propuesta: c, e, asignados y desviación (ASG.PROPUESTA_CUOTA). */
@Entity
@Table(name = "PROPUESTA_CUOTA")
public class PropuestaCuota {

    @Id
    // O-8 (S8): identificadores desde una secuencia que reserva 50 por viaje, para que Hibernate
    // inserte por lotes; con IDENTITY cada fila era un viaje AWS → Oracle Cloud (D-16)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "seq-propuesta-cuota")
    @SequenceGenerator(name = "seq-propuesta-cuota", sequenceName = "SEQ_PROPUESTA_CUOTA", allocationSize = 50)
    @Column(name = "CUOTA_ID")
    private Long id;

    @Column(name = "EMPRESA_ID", nullable = false, updatable = false)
    private Long empresaId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "PROPUESTA_ID", nullable = false, updatable = false)
    private Propuesta propuesta;

    @Column(name = "EMPLEADO_ID", nullable = false, updatable = false)
    private Long empleadoId;

    @Column(name = "CAPACIDAD", nullable = false)
    private Integer capacidad;

    @Column(name = "CUOTA_ESPERADA", nullable = false)
    private Double cuotaEsperada;

    @Column(name = "TURNOS_ASIGNADOS", nullable = false)
    private Integer turnosAsignados;

    @Column(name = "DEFICIT_PREVIO", nullable = false)
    private Double deficitPrevio;

    @Column(name = "DESVIACION", nullable = false)
    private Double desviacion;

    protected PropuestaCuota() {
        // Requerido por JPA
    }

    public PropuestaCuota(Long empresaId, Long empleadoId, int capacidad, double cuotaEsperada, int turnosAsignados,
                          double deficitPrevio, double desviacion) {
        this.empresaId = empresaId;
        this.empleadoId = empleadoId;
        this.capacidad = capacidad;
        this.cuotaEsperada = cuotaEsperada;
        this.turnosAsignados = turnosAsignados;
        this.deficitPrevio = deficitPrevio;
        this.desviacion = desviacion;
    }

    void asignarPropuesta(Propuesta propuesta) {
        this.propuesta = propuesta;
    }

    void actualizar(int turnosAsignados, double desviacion) {
        this.turnosAsignados = turnosAsignados;
        this.desviacion = desviacion;
    }

    public Long getEmpleadoId() {
        return empleadoId;
    }

    public Integer getCapacidad() {
        return capacidad;
    }

    public Double getCuotaEsperada() {
        return cuotaEsperada;
    }

    public Integer getTurnosAsignados() {
        return turnosAsignados;
    }

    public Double getDeficitPrevio() {
        return deficitPrevio;
    }

    public Double getDesviacion() {
        return desviacion;
    }
}
