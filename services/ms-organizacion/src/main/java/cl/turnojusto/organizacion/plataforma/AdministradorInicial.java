package cl.turnojusto.organizacion.plataforma;

/** Datos que ms-organizacion envía a ms-empleados para crear la ficha del administrador inicial. */
public record AdministradorInicial(Long empresaId, Long sucursalId, String rut, String nombres, String apellidos,
                                   String correo) {
}
