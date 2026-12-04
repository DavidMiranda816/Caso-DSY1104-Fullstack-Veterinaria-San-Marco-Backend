package cl.veterinariasanmarcos.veterinaria_backend.controller;

import java.util.List;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import cl.veterinariasanmarcos.veterinaria_backend.dto.*;
import cl.veterinariasanmarcos.veterinaria_backend.services.ServicioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.*;
import io.swagger.v3.oas.annotations.responses.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/servicios")
@Tag(name = "Servicios veterinarios", description = "Catálogo público de servicios y administración para ADMIN.")
public class ServicioController {
    private final ServicioService service;
    public ServicioController(ServicioService service) { this.service = service; }

    @GetMapping
    @Operation(summary = "Listar servicios", description = "Consulta pública de servicios activos. ADMIN puede incluir inactivos.")
    @ApiResponse(responseCode = "200", description = "Listado de servicios",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = ServicioResponse.class))))
    public List<ServicioResponse> listar(@RequestParam(defaultValue = "true") boolean activos, Authentication auth) {
        if (!activos && !esAdmin(auth)) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN, "Solo ADMIN puede consultar servicios inactivos");
        return service.listar(activos);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar servicio", description = "Consulta pública de un servicio activo.")
    public ServicioResponse obtener(@PathVariable Long id) { return service.obtener(id, true); }

    @PostMapping
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Crear servicio", description = "Solo ADMIN.")
    @ApiResponses({@ApiResponse(responseCode = "201", description = "Servicio creado"), @ApiResponse(responseCode = "400", description = "Datos inválidos"), @ApiResponse(responseCode = "409", description = "Código duplicado")})
    public ResponseEntity<ServicioResponse> crear(@Valid @RequestBody ServicioRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(request));
    }

    @PutMapping("/{id}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Actualizar servicio", description = "Solo ADMIN.")
    public ServicioResponse actualizar(@PathVariable Long id, @Valid @RequestBody ServicioRequest request) { return service.actualizar(id, request); }

    @DeleteMapping("/{id}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Desactivar servicio", description = "Solo ADMIN. No elimina físicamente el registro.")
    @ApiResponse(responseCode = "204", description = "Servicio desactivado")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) { service.desactivar(id); return ResponseEntity.noContent().build(); }

    private boolean esAdmin(Authentication auth) {
        return auth != null && auth.isAuthenticated() && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }
}
