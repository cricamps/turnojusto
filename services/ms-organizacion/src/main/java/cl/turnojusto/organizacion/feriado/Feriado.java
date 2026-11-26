package cl.turnojusto.organizacion.feriado;

import cl.turnojusto.organizacion.comun.Auditoria;
import cl.turnojusto.organizacion.comun.BooleanoNumerico;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDate;

/**
 * Feriado nacional o regional (comunes a todas las empresas, se cargan por migración) o día
 * especial de una sucursal (lo registra la empresa) (ORG.FERIADO).
 */
@Entity
@Table(name = "FERIADO")
public class Feriado extends Auditoria {

    public static final String NACIONAL = "NACIONAL";
    public static final String REGIONAL = "REGIONAL";
    public static final String SUCURSAL = "SUCURSAL";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "FERIADO_ID")
    private Long id;

    @Column(name = "EMPRESA_ID", updatable = false)
    private Long empresaId;

    @Column(name = "SUCURSAL_ID", updatable = false)
    private Long sucursalId;

    @Column(name = "REGION_CODIGO", updatable = false, length = 5)
    private String regionCodigo;

    @Column(name = "FECHA", nullable = false)
    private LocalDate fecha;

    @Column(name = "NOMBRE", nullable = false, length = 100)
    private String nombre;

    @Column(name = "ALCANCE", nullable = false, updatable = false, length = 10)
    private String alcance;

    @Convert(converter = BooleanoNumerico.class)
    @Column(name = "IRRENUNCIABLE", nullable = false)
    private Boolean irrenunciable = false;

    @Version
    @Column(name = "VERSION", nullable = false)
    private Long version;

    protected Feriado() {
        // Requerido por JPA
    }

    /** Día especial de una sucursal: no se generan turnos ese día en esa sucursal (CP-32). */
    public static Feriado diaEspecial(Long empresaId, Long sucursalId, LocalDate fecha, String nombre) {
        Feriado f = new Feriado();
        f.empresaId = empresaId;
        f.sucursalId = sucursalId;
        f.fecha = fecha;
        f.nombre = nombre.trim();
        f.alcance = SUCURSAL;
        return f;
    }

    /** Solo para pruebas: feriado común. */
    static Feriado comun(String alcance, String regionCodigo, LocalDate fecha, String nombre, boolean irrenunciable) {
        Feriado f = new Feriado();
        f.alcance = alcance;
        f.regionCodigo = regionCodigo;
        f.fecha = fecha;
        f.nombre = nombre;
        f.irrenunciable = irrenunciable;
        return f;
    }

    public boolean esDiaEspecial() {
        return SUCURSAL.equals(alcance);
    }

    public Long getId() {
        return id;
    }

    public Long getEmpresaId() {
        return empresaId;
    }

    public Long getSucursalId() {
        return sucursalId;
    }

    public String getRegionCodigo() {
        return regionCodigo;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public String getNombre() {
        return nombre;
    }

    public String getAlcance() {
        return alcance;
    }

    public Boolean getIrrenunciable() {
        return irrenunciable;
    }

    void setIdParaPruebas(Long id) {
        this.id = id;
    }
}
