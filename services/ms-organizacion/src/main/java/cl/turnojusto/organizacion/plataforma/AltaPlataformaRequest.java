package cl.turnojusto.organizacion.plataforma;

import cl.turnojusto.organizacion.sucursal.SucursalRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Alta de una empresa completa por el operador de plataforma: empresa, sucursal y administrador inicial. */
public record AltaPlataformaRequest(
        @NotBlank @Pattern(regexp = "^\\d{7,8}-[\\dkK]$", message = "El RUT no es válido") String rut,
        @NotBlank @Size(max = 150) String razonSocial,
        @Size(max = 100) String nombreFantasia,
        @NotBlank @Email(message = "El correo no es válido") String correoContacto,
        @Pattern(regexp = "^$|^\\+?[0-9 ]{8,15}$", message = "El teléfono no es válido") String telefono,
        @NotNull @Valid SucursalRequest sucursal,
        @NotNull @Valid Administrador administrador) {

    /** Ficha del administrador inicial; se vincula a su cuenta de Entra en el primer inicio de sesión. */
    public record Administrador(
            @NotBlank @Pattern(regexp = "^\\d{7,8}-[\\dkK]$", message = "El RUT del administrador no es válido") String rut,
            @NotBlank @Size(max = 80) String nombres,
            @NotBlank @Size(max = 80) String apellidos,
            @NotBlank @Email(message = "El correo del administrador no es válido") String correo) {
    }
}
