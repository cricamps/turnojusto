package cl.turnojusto.empleados.disponibilidad;

import cl.turnojusto.empleados.empleado.Auditoria;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDate;

/** Rango de fechas en que un empleado no puede cubrir turnos (EMP.DISPONIBILIDAD). */
@Entity
@Table(name = "DISPONIBILIDAD")
public class Disponibilidad extends Auditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "DISPONIBILIDAD_ID")
    private Long id;

    @Column(name = "EMPRESA_ID", nullable = false, updatable = false)
    private Long empresaId;

    @Column(name = "SUCURSAL_ID", nullable = false, updatable = false)
    private Long sucursalId;

    @Column(name = "EMPLEADO_ID", nullable = false, updatable = false)
    private Long empleadoId;

    @Column(name = "FECHA_DESDE", nullable = false)
    private LocalDate fechaDesde;

    @Column(name = "FECHA_HASTA", nullable = false)
    private LocalDate fechaHasta;

    @Enumerated(EnumType.STRING)
    @Column(name = "TIPO", nullable = false, length = 12)
    private TipoRestriccion tipo;

    @Column(name = "MOTIVO", length = 200)
    private String motivo;

    @Version
    @Column(name = "VERSION", nullable = false)
    private Long version;

    protected Disponibilidad() {
        // Requerido por JPA
    }

    public Disponibilidad(Long empresaId, Long sucursalId, Long empleadoId, LocalDate fechaDesde, LocalDate fechaHasta,
                          TipoRestriccion tipo, String motivo) {
        this.empresaId = empresaId;
        this.sucursalId = sucursalId;
        this.empleadoId = empleadoId;
        this.fechaDesde = fechaDesde;
        this.fechaHasta = fechaHasta;
        this.tipo = tipo;
        this.motivo = motivo == null || motivo.isBlank() ? null : motivo.trim();
    }

    public Long getId() {
        return id;
    }

    public Long getEmpleadoId() {
        return empleadoId;
    }

    public Long getSucursalId() {
        return sucursalId;
    }

    public LocalDate getFechaDesde() {
        return fechaDesde;
    }

    public LocalDate getFechaHasta() {
        return fechaHasta;
    }

    public TipoRestriccion getTipo() {
        return tipo;
    }

    public String getMotivo() {
        return motivo;
    }

    void setIdParaPruebas(Long id) {
        this.id = id;
    }
}
