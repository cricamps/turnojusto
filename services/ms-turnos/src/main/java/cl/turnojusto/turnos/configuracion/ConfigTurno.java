package cl.turnojusto.turnos.configuracion;

import cl.turnojusto.turnos.comun.Auditoria;
import cl.turnojusto.turnos.comun.BooleanoNumerico;
import cl.turnojusto.turnos.comun.ReglaNegocioException;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDate;
import java.time.LocalTime;

/** Turno tipo de un equipo: día, horario, dotación y vigencia (TUR.CONFIG_TURNO). */
@Entity
@Table(name = "CONFIG_TURNO")
public class ConfigTurno extends Auditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "CONFIG_TURNO_ID")
    private Long id;

    @Column(name = "EMPRESA_ID", nullable = false, updatable = false)
    private Long empresaId;

    @Column(name = "SUCURSAL_ID", nullable = false, updatable = false)
    private Long sucursalId;

    @Column(name = "EQUIPO_ID", nullable = false, updatable = false)
    private Long equipoId;

    @Column(name = "NOMBRE", nullable = false, length = 60)
    private String nombre;

    @Column(name = "DIA_SEMANA", nullable = false)
    private Integer diaSemana;

    @Column(name = "HORA_INICIO", nullable = false, length = 5)
    private String horaInicio;

    @Column(name = "HORA_FIN", nullable = false, length = 5)
    private String horaFin;

    @Column(name = "PERSONAS_REQUERIDAS", nullable = false)
    private Integer personasRequeridas;

    @Column(name = "VIGENTE_DESDE", nullable = false)
    private LocalDate vigenteDesde;

    @Column(name = "VIGENTE_HASTA")
    private LocalDate vigenteHasta;

    @Convert(converter = BooleanoNumerico.class)
    @Column(name = "ACTIVO", nullable = false)
    private Boolean activo = true;

    @Convert(converter = BooleanoNumerico.class)
    @Column(name = "FUERA_DE_HORARIO", nullable = false)
    private Boolean fueraDeHorario = false;

    @Version
    @Column(name = "VERSION", nullable = false)
    private Long version;

    protected ConfigTurno() {
        // Requerido por JPA
    }

    public ConfigTurno(Long empresaId, Long sucursalId, Long equipoId) {
        this.empresaId = empresaId;
        this.sucursalId = sucursalId;
        this.equipoId = equipoId;
    }

    /**
     * Define el turno. La hora de término puede ser menor que la de inicio (cruza la
     * medianoche), pero no igual. La marca "fuera de horario" se calcula contra el horario de
     * la sucursal (CP-25): es un aviso para el coordinador, no un error.
     */
    public void definir(String nombre, int diaSemana, String horaInicio, String horaFin, int personas,
                        LocalDate vigenteDesde, LocalDate vigenteHasta, String apertura, String cierre) {
        if (horaInicio.equals(horaFin)) {
            throw new ReglaNegocioException("La hora de término debe ser distinta de la de inicio");
        }
        if (vigenteHasta != null && vigenteHasta.isBefore(vigenteDesde)) {
            throw new ReglaNegocioException("El fin de la vigencia no puede ser anterior a su inicio");
        }
        this.nombre = nombre.trim();
        this.diaSemana = diaSemana;
        this.horaInicio = horaInicio;
        this.horaFin = horaFin;
        this.personasRequeridas = personas;
        this.vigenteDesde = vigenteDesde;
        this.vigenteHasta = vigenteHasta;
        this.fueraDeHorario = fueraDeHorario(horaInicio, horaFin, apertura, cierre);
    }

    static boolean fueraDeHorario(String inicio, String fin, String apertura, String cierre) {
        if (apertura == null || cierre == null) {
            return false;
        }
        LocalTime i = LocalTime.parse(inicio);
        LocalTime f = LocalTime.parse(fin);
        boolean cruzaMedianoche = !f.isAfter(i);
        return cruzaMedianoche || i.isBefore(LocalTime.parse(apertura)) || f.isAfter(LocalTime.parse(cierre));
    }

    /** Indica si la vigencia de este turno se cruza con otra. */
    public boolean seCruzaCon(LocalDate desde, LocalDate hasta) {
        LocalDate finEste = vigenteHasta == null ? LocalDate.MAX : vigenteHasta;
        LocalDate finOtro = hasta == null ? LocalDate.MAX : hasta;
        return !vigenteDesde.isAfter(finOtro) && !desde.isAfter(finEste);
    }

    public void cambiarEstado(boolean activo) {
        this.activo = activo;
    }

    /** Termina la vigencia (para cambiar un turno que ya se usa en un calendario publicado). */
    public void finalizarVigencia(LocalDate hasta) {
        if (hasta.isBefore(vigenteDesde)) {
            throw new ReglaNegocioException("El fin de la vigencia no puede ser anterior a su inicio");
        }
        this.vigenteHasta = hasta;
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

    public String getNombre() {
        return nombre;
    }

    public Integer getDiaSemana() {
        return diaSemana;
    }

    public String getHoraInicio() {
        return horaInicio;
    }

    public String getHoraFin() {
        return horaFin;
    }

    public Integer getPersonasRequeridas() {
        return personasRequeridas;
    }

    public LocalDate getVigenteDesde() {
        return vigenteDesde;
    }

    public LocalDate getVigenteHasta() {
        return vigenteHasta;
    }

    public Boolean getActivo() {
        return activo;
    }

    public Boolean getFueraDeHorario() {
        return fueraDeHorario;
    }

    public Long getVersion() {
        return version;
    }

    void setIdParaPruebas(Long id) {
        this.id = id;
    }
}
