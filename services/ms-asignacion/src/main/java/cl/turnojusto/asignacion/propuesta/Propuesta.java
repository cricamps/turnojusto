package cl.turnojusto.asignacion.propuesta;

import cl.turnojusto.asignacion.comun.ReglaNegocioException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/** Resultado de una ejecución del algoritmo para un equipo y mes (ASG.PROPUESTA). */
@Entity
@Table(name = "PROPUESTA")
public class Propuesta {

    public static final String GENERADA = "GENERADA";
    public static final String AJUSTADA = "AJUSTADA";
    public static final String PUBLICADA = "PUBLICADA";
    public static final String DESCARTADA = "DESCARTADA";

    @Id
    // O-8 (S8): identificadores desde una secuencia que reserva 50 por viaje, para que Hibernate
    // inserte por lotes; con IDENTITY cada fila era un viaje AWS → Oracle Cloud (D-16)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "seq-propuesta")
    @SequenceGenerator(name = "seq-propuesta", sequenceName = "SEQ_PROPUESTA", allocationSize = 50)
    @Column(name = "PROPUESTA_ID")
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

    @Column(name = "ESTADO", nullable = false, length = 10)
    private String estado = GENERADA;

    @Column(name = "TOTAL_TURNOS_PERSONA", nullable = false)
    private Integer totalTurnosPersona;

    @Column(name = "SUMA_CAPACIDAD", nullable = false)
    private Integer sumaCapacidad;

    @Column(name = "DESVIACION_MAXIMA", nullable = false)
    private Double desviacionMaxima;

    @Column(name = "PCT_EXCEPCIONES", nullable = false)
    private Double pctExcepciones;

    @Column(name = "DURACION_MS")
    private Long duracionMs;

    @Column(name = "TURNOS_OMITIDOS", nullable = false)
    private Integer turnosOmitidos = 0;

    @Column(name = "GENERADA_POR", nullable = false, updatable = false, length = 36)
    private String generadaPor;

    @Column(name = "GENERADA_EN", nullable = false, updatable = false)
    private OffsetDateTime generadaEn;

    @Column(name = "CALENDARIO_ID")
    private Long calendarioId;

    @Column(name = "PUBLICADA_EN")
    private OffsetDateTime publicadaEn;

    @Column(name = "PUBLICADA_POR", length = 36)
    private String publicadaPor;

    @Version
    @Column(name = "VERSION", nullable = false)
    private Long version;

    @OneToMany(mappedBy = "propuesta", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("empleadoId ASC")
    private List<PropuestaCuota> cuotas = new ArrayList<>();

    @OneToMany(mappedBy = "propuesta", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("fecha ASC, configTurnoId ASC, empleadoId ASC")
    private List<PropuestaDetalle> detalles = new ArrayList<>();

    @OneToMany(mappedBy = "propuesta", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("fecha ASC")
    private List<PropuestaExcepcion> excepciones = new ArrayList<>();

    protected Propuesta() {
        // Requerido por JPA
    }

    public Propuesta(Long empresaId, Long sucursalId, Long equipoId, int anio, int mes, String generadaPor) {
        this.empresaId = empresaId;
        this.sucursalId = sucursalId;
        this.equipoId = equipoId;
        this.anio = anio;
        this.mes = mes;
        this.generadaPor = generadaPor;
        this.generadaEn = OffsetDateTime.now();
    }

    /** Guarda los indicadores de equidad de la ejecución. */
    public void registrarIndicadores(int totalTurnosPersona, int sumaCapacidad, double desviacionMaxima,
                                     double pctExcepciones, long duracionMs, int turnosOmitidos) {
        this.totalTurnosPersona = totalTurnosPersona;
        this.sumaCapacidad = sumaCapacidad;
        this.desviacionMaxima = desviacionMaxima;
        this.pctExcepciones = pctExcepciones;
        this.duracionMs = duracionMs;
        this.turnosOmitidos = turnosOmitidos;
    }

    public void agregar(PropuestaCuota c) {
        c.asignarPropuesta(this);
        cuotas.add(c);
    }

    public void agregar(PropuestaDetalle d) {
        d.asignarPropuesta(this);
        detalles.add(d);
    }

    public void agregar(PropuestaExcepcion e) {
        e.asignarPropuesta(this);
        excepciones.add(e);
    }

    public boolean esEditable() {
        return GENERADA.equals(estado) || AJUSTADA.equals(estado);
    }

    public void exigirEditable() {
        if (!esEditable()) {
            throw new ReglaNegocioException("La propuesta está " + estado.toLowerCase()
                    + " y ya no se puede modificar; genera una nueva");
        }
    }

    /** Tras una edición manual: queda AJUSTADA y con la nueva desviación máxima. */
    public void marcarAjustada(double desviacionMaxima) {
        this.estado = AJUSTADA;
        this.desviacionMaxima = desviacionMaxima;
    }

    public void descartar() {
        exigirEditable();
        this.estado = DESCARTADA;
    }

    public void publicar(Long calendarioId, String usuarioOid) {
        exigirEditable();
        this.estado = PUBLICADA;
        this.calendarioId = calendarioId;
        this.publicadaEn = OffsetDateTime.now();
        this.publicadaPor = usuarioOid;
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

    public String getEstado() {
        return estado;
    }

    public Integer getTotalTurnosPersona() {
        return totalTurnosPersona;
    }

    public Integer getSumaCapacidad() {
        return sumaCapacidad;
    }

    public Double getDesviacionMaxima() {
        return desviacionMaxima;
    }

    public Double getPctExcepciones() {
        return pctExcepciones;
    }

    public Long getDuracionMs() {
        return duracionMs;
    }

    public Integer getTurnosOmitidos() {
        return turnosOmitidos;
    }

    public OffsetDateTime getGeneradaEn() {
        return generadaEn;
    }

    public Long getCalendarioId() {
        return calendarioId;
    }

    public OffsetDateTime getPublicadaEn() {
        return publicadaEn;
    }

    public Long getVersion() {
        return version;
    }

    public List<PropuestaCuota> getCuotas() {
        return cuotas;
    }

    public List<PropuestaDetalle> getDetalles() {
        return detalles;
    }

    public List<PropuestaExcepcion> getExcepciones() {
        return excepciones;
    }

    void setIdParaPruebas(Long id) {
        this.id = id;
    }
}
