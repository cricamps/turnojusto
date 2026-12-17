package cl.turnojusto.empleados.plataforma;

/** Ficha del administrador inicial que ms-organizacion pide al crear una empresa nueva. */
public record AdministradorInicial(Long empresaId, Long sucursalId, String rut, String nombres, String apellidos,
                                   String correo) {
}
