package cl.turnojusto.turnos.calendario;

import cl.turnojusto.turnos.comun.Auditoria;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Versión del calendario mensual de un equipo (TUR.CALENDARIO). Cada publicación crea una
 * versión nueva (1, 2, …); la anterior queda REEMPLAZADA y solo una está PUBLICADA.
 */
@Entity
@Table(name = "CALENDARIO")
public class Calendario extends Auditoria {

    public static final String PUBLICADO = "PUBLICADO";
    public static final String REEMPLAZADO = "REEMPLAZADO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "CALENDARIO_ID")
    private Long id;

    @Column(name = "EMPRESA_ID", nullable = false, updatable = false)
    private Long empresaId;

    @Column(name = "SUCURSAL_ID", nullable = false, updatable = false)
    private Long sucursalId;

    @Column(name = "EQUIPO_ID", nullable = false, updatable = false)
    private Long equipoId;

    @Column(name = "ANIO", nullable = false, updatable = false)
    private Integer anio;

    @Column(name = "MES", nullable = false, updatable = false)
    private Integer mes;

    /** Versión del calendario del mes (no confundir con el bloqueo optimista). */
    @Column(name = "VERSION", nullable = false, updatable = false)
    private Integer numeroVersion;

    @Column(name = "ESTADO", nullable = false, length = 12)
    private String estado = PUBLICADO;

    @Column(name = "PROPUESTA_ID", updatable = false)
    private Long propuestaId;

    @Column(name = "PUBLICADO_EN")
    private OffsetDateTime publicadoEn;

    @Column(name = "PUBLICADO_POR", length = 36)
    private String publicadoPor;

    @Version
    @Column(name = "VERSION_REGISTRO", nullable = false)
    private Long versionRegistro;

    @OneToMany(mappedBy = "calendario", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("fecha ASC, configTurnoId ASC, empleadoId ASC")
    private List<AsignacionTurno> asignaciones = new ArrayList<>();

    protected Calendario() {
        // Requerido por JPA
    }

    public Calendario(Long empresaId, Long sucursalId, Long equipoId, int anio, int mes, int numeroVersion,
                      Long propuestaId, String publicadoPor) {
        this.empresaId = empresaId;
        this.sucursalId = sucursalId;
        this.equipoId = equipoId;
        this.anio = anio;
        this.mes = mes;
        this.numeroVersion = numeroVersion;
        this.propuestaId = propuestaId;
        this.publicadoPor = publicadoPor;
        this.publicadoEn = OffsetDateTime.now();
    }

    public void agregar(AsignacionTurno a) {
        a.asignarCalendario(this);
        asignaciones.add(a);
    }

    public void reemplazar() {
        this.estado = REEMPLAZADO;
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

    public Long getEquipoId() {
        return equipoId;
    }

    public Integer getAnio() {
        return anio;
    }

    public Integer getMes() {
        return mes;
    }

    public Integer getNumeroVersion() {
        return numeroVersion;
    }

    public String getEstado() {
        return estado;
    }

    public Long getPropuestaId() {
        return propuestaId;
    }

    public OffsetDateTime getPublicadoEn() {
        return publicadoEn;
    }

    public String getPublicadoPor() {
        return publicadoPor;
    }

    public List<AsignacionTurno> getAsignaciones() {
        return asignaciones;
    }

    void setIdParaPruebas(Long id) {
        this.id = id;
    }
}
