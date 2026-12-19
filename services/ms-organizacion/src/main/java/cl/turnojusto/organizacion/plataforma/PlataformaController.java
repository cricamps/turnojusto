package cl.turnojusto.organizacion.plataforma;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Alta de empresas por el operador de plataforma: {@code /api/v1/plataforma/empresas}.
 * Solo las cuentas cuyo {@code oid} figura en la variable {@code TJ_PLATAFORMA_OIDS} pueden usarlo.
 */
@RestController
@RequestMapping("/api/v1/plataforma")
@Tag(name = "Plataforma", description = "Alta de empresas por el operador de plataforma")
@SecurityRequirement(name = "entra")
public class PlataformaController {

    private final PlataformaService servicio;
    private final Set<String> operadores;

    public PlataformaController(PlataformaService servicio, @Value("${tj.plataforma.oids:}") String oids) {
        this.servicio = servicio;
        this.operadores = Arrays.stream(oids.split(",")).map(String::trim).filter(s -> !s.isBlank())
                .collect(Collectors.toUnmodifiableSet());
    }

    @PostMapping("/empresas")
    @Operation(summary = "Crear empresa, sucursal y administrador inicial (solo operador de plataforma)")
    public ResponseEntity<AltaResponse> crear(@Valid @RequestBody AltaPlataformaRequest req,
                                              @AuthenticationPrincipal Jwt jwt) {
        String oid = Optional.ofNullable(jwt.getClaimAsString("oid")).orElse(jwt.getSubject());
        if (!operadores.contains(oid)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(servicio.alta(req, jwt.getTokenValue(), oid));
    }
}
