package cl.turnojusto.empleados.plataforma;

import cl.turnojusto.empleados.empleado.Empleado;
import cl.turnojusto.empleados.empleado.EmpleadoRepository;
import cl.turnojusto.empleados.seguridad.Rol;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Ficha del administrador inicial de una empresa nueva: {@code /api/v1/plataforma/administradores}.
 * Lo llama ms-organizacion con el token del operador de plataforma (lista {@code TJ_PLATAFORMA_OIDS}).
 * La cuenta de Entra se vincula al primer inicio de sesión por correo.
 */
@RestController
@RequestMapping("/api/v1/plataforma")
@Tag(name = "Plataforma", description = "Administrador inicial de empresas nuevas (solo operador)")
@SecurityRequirement(name = "entra")
public class PlataformaEmpleadosController {

    private static final ZoneId CHILE = ZoneId.of("America/Santiago");

    private final EmpleadoRepository empleados;
    private final Set<String> operadores;

    public PlataformaEmpleadosController(EmpleadoRepository empleados,
                                         @Value("${tj.plataforma.oids:}") String oids) {
        this.empleados = empleados;
        this.operadores = Arrays.stream(oids.split(",")).map(String::trim).filter(s -> !s.isBlank())
                .collect(Collectors.toUnmodifiableSet());
    }

    @PostMapping("/administradores")
    @Transactional
    @Operation(summary = "Crear la ficha del administrador inicial de una empresa nueva (solo operador)")
    public ResponseEntity<Void> crear(@RequestBody AdministradorInicial req, @AuthenticationPrincipal Jwt jwt) {
        String oid = Optional.ofNullable(jwt.getClaimAsString("oid")).orElse(jwt.getSubject());
        if (!operadores.contains(oid)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        Empleado admin = new Empleado(req.empresaId(), req.sucursalId(), null, req.rut(), req.nombres(),
                req.apellidos(), req.correo(), LocalDate.now(CHILE), Rol.ADMINISTRADOR);
        Empleado guardado = empleados.save(admin);
        return ResponseEntity.created(URI.create("/api/v1/empleados/" + guardado.getId())).build();
    }
}
