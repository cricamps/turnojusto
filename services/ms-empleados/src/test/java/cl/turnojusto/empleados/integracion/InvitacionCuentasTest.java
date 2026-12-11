package cl.turnojusto.empleados.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.turnojusto.empleados.empleado.Empleado;
import cl.turnojusto.empleados.empleado.EmpleadoRepository;
import cl.turnojusto.empleados.seguridad.Rol;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

class InvitacionCuentasTest {

    private ProveedorIdentidad identidad;
    private EmpleadoRepository empleados;
    private List<Runnable> encoladas;
    private InvitacionCuentas invitaciones;
    private Empleado empleado;

    @BeforeEach
    void preparar() {
        identidad = mock(ProveedorIdentidad.class);
        empleados = mock(EmpleadoRepository.class);
        encoladas = new ArrayList<>();
        invitaciones = new InvitacionCuentas(identidad, empleados,
                new TransactionTemplate(mock(PlatformTransactionManager.class)), encoladas::add);
        empleado = new Empleado(1000L, 1001L, 2001L, "12345678-5", "Ana", "Pérez", "ana@demo.cl",
                LocalDate.of(2026, 12, 10), Rol.EMPLEADO);
    }

    @Test
    @DisplayName("D-19: la invitación espera al commit y no corre en el hilo de la solicitud")
    void esperaAlCommit() {
        TransactionSynchronizationManager.initSynchronization();
        try {
            invitaciones.invitarDespuesDelCommit(50L, "ana@demo.cl", "Ana Pérez");
            assertThat(encoladas).isEmpty();
            verify(identidad, never()).crearCuenta(any(), any());
            TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCommit());
            assertThat(encoladas).hasSize(1);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("D-19: con el Object ID de Graph vincula la cuenta del empleado")
    void vinculaCuenta() {
        when(identidad.crearCuenta("ana@demo.cl", "Ana Pérez")).thenReturn(Optional.of("oid-nuevo"));
        when(empleados.findByUsuarioOid("oid-nuevo")).thenReturn(Optional.empty());
        when(empleados.findById(50L)).thenReturn(Optional.of(empleado));
        invitaciones.invitarDespuesDelCommit(50L, "ana@demo.cl", "Ana Pérez");
        encoladas.forEach(Runnable::run);
        assertThat(empleado.getUsuarioOid()).isEqualTo("oid-nuevo");
    }

    @Test
    @DisplayName("D-19: no vincula un Object ID que ya usa otra ficha")
    void noDuplicaCuenta() {
        when(identidad.crearCuenta(any(), any())).thenReturn(Optional.of("oid-usado"));
        when(empleados.findByUsuarioOid("oid-usado")).thenReturn(Optional.of(mock(Empleado.class)));
        invitaciones.invitarDespuesDelCommit(50L, "ana@demo.cl", "Ana Pérez");
        encoladas.forEach(Runnable::run);
        verify(empleados, never()).findById(any());
        assertThat(empleado.getUsuarioOid()).isNull();
    }

    @Test
    @DisplayName("D-19: si Graph falla, el registro no se ve afectado y la cuenta se vincula al primer ingreso")
    void toleraFallaDeGraph() {
        when(identidad.crearCuenta(any(), any())).thenThrow(new IllegalStateException("Graph no responde"));
        invitaciones.invitarDespuesDelCommit(50L, "ana@demo.cl", "Ana Pérez");
        encoladas.forEach(Runnable::run);
        verify(empleados, never()).findById(any());
    }
}
