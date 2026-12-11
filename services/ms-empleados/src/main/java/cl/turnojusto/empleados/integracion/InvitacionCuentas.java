package cl.turnojusto.empleados.integracion;

import cl.turnojusto.empleados.empleado.EmpleadoRepository;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Envía la invitación de Microsoft Entra de un empleado recién registrado sin hacer esperar al
 * Administrador (defecto D-19).
 *
 * <p>Antes la invitación (token, búsqueda del usuario e invitación en Microsoft Graph) se hacía
 * dentro de la transacción del registro: en QA el POST /v1/empleados tardó 15,8 s y la conexión a
 * Oracle quedaba tomada todo ese tiempo. Ahora la ficha se guarda primero y la invitación se envía
 * después del commit, en un hilo aparte. Si Graph entrega el Object ID, la cuenta se vincula en una
 * transacción corta; si no responde, la cuenta se vincula igual en el primer ingreso de la persona
 * (ResolutorContexto la busca por correo).</p>
 */
@Component
public class InvitacionCuentas {

    private static final Logger LOG = LoggerFactory.getLogger(InvitacionCuentas.class);

    private final ProveedorIdentidad identidad;
    private final EmpleadoRepository empleados;
    private final TransactionTemplate transaccion;
    private final Executor ejecutor;

    @Autowired
    public InvitacionCuentas(ProveedorIdentidad identidad, EmpleadoRepository empleados,
                             PlatformTransactionManager transacciones) {
        this(identidad, empleados, new TransactionTemplate(transacciones),
                Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("invitacion-entra-", 0).factory()));
    }

    InvitacionCuentas(ProveedorIdentidad identidad, EmpleadoRepository empleados, TransactionTemplate transaccion,
                      Executor ejecutor) {
        this.identidad = identidad;
        this.empleados = empleados;
        this.transaccion = transaccion;
        this.ejecutor = ejecutor;
    }

    /**
     * Programa la invitación para cuando la transacción actual confirme; si no hay transacción,
     * la programa de inmediato. Nunca bloquea al llamador.
     */
    public void invitarDespuesDelCommit(Long empleadoId, String correo, String nombre) {
        Runnable tarea = () -> invitar(empleadoId, correo, nombre);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    ejecutor.execute(tarea);
                }
            });
        } else {
            ejecutor.execute(tarea);
        }
    }

    void invitar(Long empleadoId, String correo, String nombre) {
        long inicio = System.nanoTime();
        try {
            identidad.crearCuenta(correo, nombre).ifPresent(oid -> transaccion.executeWithoutResult(estado -> {
                if (empleados.findByUsuarioOid(oid).isPresent()) {
                    return;
                }
                empleados.findById(empleadoId)
                        .filter(e -> e.getUsuarioOid() == null)
                        .ifPresent(e -> e.vincularCuenta(oid));
            }));
            LOG.info("Invitación de Entra del empleado {} procesada en {} ms", empleadoId,
                    (System.nanoTime() - inicio) / 1_000_000);
        } catch (RuntimeException e) {
            LOG.warn("No se pudo procesar la invitación de Entra del empleado {}: {}", empleadoId, e.getMessage());
        }
    }
}
