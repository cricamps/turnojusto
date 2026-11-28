package cl.turnojusto.turnos.reemplazo;

import cl.turnojusto.turnos.comun.Auditoria;
import cl.turnojusto.turnos.comun.ReglaNegocioException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.OffsetDateTime;
import java.util.Objects;

/**
 * Solicitud de reemplazo de un turno publicado (TUR.REEMPLAZO, F10) con doble aprobación.
 *
 * <p>La decisión de <b>destino</b> la toma el coordinador de la sucursal del turno (acepta la
 * incorporación) y se exige siempre. La de <b>origen</b> la toma el coordinador de la sucursal
 * del reemplazante (autoriza su salida) y solo existe en un reemplazo entre sucursales. Las
 * transiciones de estado viven en esta clase y replican las reglas CK_REEMPLAZO_3 a 8 de la base,
 * que además las asegura.</p>
 */
@Entity
@Table(name = "REEMPLAZO")
public class Reemplazo extends Auditoria {

    public static final String SOLICITADO = "SOLICITADO";
    public static final String APROBACION_PARCIAL = "APROBACION_PARCIAL";
    public static final String APROBADO = "APROBADO";
    public static final String RECHAZADO = "RECHAZADO";
    public static final String CANCELADO = "CANCELADO";
    public static final String VENCIDO = "VENCIDO";
    public static final String INTERNO = "INTERNO";
    public static final String ENTRE_SUCURSALES = "ENTRE_SUCURSALES";

    /** Lado de la decisión. */
    public enum Lado { DESTINO, ORIGEN }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "REEMPLAZO_ID")
    private Long id;

    @Column(name = "EMPRESA_ID", nullable = false, updatable = false)
    private Long empresaId;

    @Column(name = "SUCURSAL_ID", nullable = false, updatable = false)
    private Long sucursalId;

    @Column(name = "ASIGNACION_TURNO_ID", nullable = false, updatable = false)
    private Long asignacionTurnoId;

    @Column(name = "SOLICITANTE_ID", nullable = false, updatable = false)
    private Long solicitanteId;

    @Column(name = "REEMPLAZANTE_ID", nullable = false, updatable = false)
    private Long reemplazanteId;

    @Column(name = "SUCURSAL_REEMPLAZANTE_ID", nullable = false, updatable = false)
    private Long sucursalReemplazanteId;

    @Column(name = "MOTIVO", nullable = false, length = 200)
    private String motivo;

    @Column(name = "ESTADO", nullable = false, length = 20)
    private String estado = SOLICITADO;

    /** Columna virtual de la base: INTERNO o ENTRE_SUCURSALES. */
    @Column(name = "TIPO", insertable = false, updatable = false)
    private String tipoBase;

    @Column(name = "DECISION_DESTINO", length = 10)
    private String decisionDestino;
    @Column(name = "DESTINO_COORDINADOR_ID")
    private Long destinoCoordinadorId;
    @Column(name = "DESTINO_DECIDIDO_POR", length = 36)
    private String destinoDecididoPor;
    @Column(name = "DESTINO_DECIDIDO_EN")
    private OffsetDateTime destinoDecididoEn;
    @Column(name = "DESTINO_COMENTARIO", length = 300)
    private String destinoComentario;

    @Column(name = "DECISION_ORIGEN", length = 10)
    private String decisionOrigen;
    @Column(name = "ORIGEN_COORDINADOR_ID")
    private Long origenCoordinadorId;
    @Column(name = "ORIGEN_DECIDIDO_POR", length = 36)
    private String origenDecididoPor;
    @Column(name = "ORIGEN_DECIDIDO_EN")
    private OffsetDateTime origenDecididoEn;
    @Column(name = "ORIGEN_COMENTARIO", length = 300)
    private String origenComentario;

    @Version
    @Column(name = "VERSION", nullable = false)
    private Long version;

    protected Reemplazo() {
        // Requerido por JPA
    }

    public Reemplazo(Long empresaId, Long sucursalId, Long asignacionTurnoId, Long solicitanteId, Long reemplazanteId,
                     Long sucursalReemplazanteId, String motivo) {
        if (Objects.equals(solicitanteId, reemplazanteId)) {
            throw new ReglaNegocioException("No puedes reemplazarte a ti mismo");
        }
        this.empresaId = empresaId;
        this.sucursalId = sucursalId;
        this.asignacionTurnoId = asignacionTurnoId;
        this.solicitanteId = solicitanteId;
        this.reemplazanteId = reemplazanteId;
        this.sucursalReemplazanteId = sucursalReemplazanteId;
        this.motivo = motivo;
    }

    /** Calculado igual que la columna virtual, para no depender de releer la fila. */
    public String getTipo() {
        return Objects.equals(sucursalId, sucursalReemplazanteId) ? INTERNO : ENTRE_SUCURSALES;
    }

    public boolean abierto() {
        return SOLICITADO.equals(estado) || APROBACION_PARCIAL.equals(estado);
    }

    /** Decisión aún pendiente en ese lado (origen solo existe entre sucursales). */
    public boolean pendiente(Lado lado) {
        if (!abierto()) {
            return false;
        }
        return lado == Lado.DESTINO ? decisionDestino == null
                : ENTRE_SUCURSALES.equals(getTipo()) && decisionOrigen == null;
    }

    /** Sucursal cuyo coordinador decide ese lado. */
    public Long sucursalDe(Lado lado) {
        return lado == Lado.DESTINO ? sucursalId : sucursalReemplazanteId;
    }

    /**
     * Registra una decisión y deja el estado coherente con CK_REEMPLAZO_8.
     *
     * @param coordinadorId ficha de quien decide (no puede ser el solicitante, el reemplazante ni
     *                      quien ya decidió el otro lado; CK_REEMPLAZO_7)
     * @return {@code true} si con esta decisión el reemplazo quedó APROBADO
     */
    public boolean decidir(Lado lado, boolean aprueba, String comentario, Long coordinadorId, String oid,
                           OffsetDateTime ahora) {
        if (!pendiente(lado)) {
            throw new ReglaNegocioException("Esta decisión ya no está pendiente");
        }
        if (Objects.equals(coordinadorId, solicitanteId) || Objects.equals(coordinadorId, reemplazanteId)) {
            throw new ReglaNegocioException("No puedes decidir un reemplazo en el que participas");
        }
        Long otro = lado == Lado.DESTINO ? origenCoordinadorId : destinoCoordinadorId;
        if (otro != null && otro.equals(coordinadorId)) {
            throw new ReglaNegocioException("La otra sucursal debe aprobarlo un coordinador distinto");
        }
        String texto = comentario == null || comentario.isBlank() ? null : comentario.strip();
        if (!aprueba && texto == null) {
            throw new ReglaNegocioException("Indica el motivo del rechazo");
        }
        String valor = aprueba ? APROBADO : RECHAZADO;
        if (lado == Lado.DESTINO) {
            decisionDestino = valor;
            destinoCoordinadorId = coordinadorId;
            destinoDecididoPor = oid;
            destinoDecididoEn = ahora;
            destinoComentario = texto;
        } else {
            decisionOrigen = valor;
            origenCoordinadorId = coordinadorId;
            origenDecididoPor = oid;
            origenDecididoEn = ahora;
            origenComentario = texto;
        }
        if (!aprueba) {
            estado = RECHAZADO;
        } else if (APROBADO.equals(decisionDestino)
                && (INTERNO.equals(getTipo()) || APROBADO.equals(decisionOrigen))) {
            estado = APROBADO;
        } else {
            estado = APROBACION_PARCIAL;
        }
        return APROBADO.equals(estado);
    }

    /** El solicitante retira la solicitud antes de que se complete. */
    public void cancelar() {
        if (!abierto()) {
            throw new ReglaNegocioException("Solo se puede cancelar una solicitud abierta");
        }
        estado = CANCELADO;
    }

    /** El turno empezó sin todas las aprobaciones: queda con el solicitante. */
    public void vencer() {
        if (abierto()) {
            estado = VENCIDO;
        }
    }

    void setIdParaPruebas(Long id) {
        this.id = id;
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

    public Long getAsignacionTurnoId() {
        return asignacionTurnoId;
    }

    public Long getSolicitanteId() {
        return solicitanteId;
    }

    public Long getReemplazanteId() {
        return reemplazanteId;
    }

    public Long getSucursalReemplazanteId() {
        return sucursalReemplazanteId;
    }

    public String getMotivo() {
        return motivo;
    }

    public String getEstado() {
        return estado;
    }

    public String getDecisionDestino() {
        return decisionDestino;
    }

    public Long getDestinoCoordinadorId() {
        return destinoCoordinadorId;
    }

    public OffsetDateTime getDestinoDecididoEn() {
        return destinoDecididoEn;
    }

    public String getDestinoComentario() {
        return destinoComentario;
    }

    public String getDecisionOrigen() {
        return decisionOrigen;
    }

    public Long getOrigenCoordinadorId() {
        return origenCoordinadorId;
    }

    public OffsetDateTime getOrigenDecididoEn() {
        return origenDecididoEn;
    }

    public String getOrigenComentario() {
        return origenComentario;
    }

    public Long getVersion() {
        return version;
    }
}
