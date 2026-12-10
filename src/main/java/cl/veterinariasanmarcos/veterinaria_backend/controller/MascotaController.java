package cl.veterinariasanmarcos.veterinaria_backend.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cl.veterinariasanmarcos.veterinaria_backend.dto.EspecieMascotaResponse;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MascotaRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MascotaResponse;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MascotaUpdateRequest;
import cl.veterinariasanmarcos.veterinaria_backend.services.MascotaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/mascotas")
@Tag(name = "Mascotas", description = "Registro de mascotas con aislamiento por propietario.")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
        @ApiResponse(responseCode = "401", description = "Autenticación ausente o inválida", content = @Content),
        @ApiResponse(responseCode = "403", description = "Rol sin permisos", content = @Content),
        @ApiResponse(responseCode = "404", description = "Mascota o propietario no encontrado", content = @Content)
})
public class MascotaController {
    private final MascotaService service;

    public MascotaController(MascotaService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Listar mascotas", description = "CLIENTE ve solo sus mascotas. Por defecto se listan activas; RECEPCIONISTA y ADMIN pueden solicitar también inactivas con activos=false.")
    @ApiResponse(responseCode = "200", description = "Listado de mascotas", content = @Content(array = @ArraySchema(schema = @Schema(implementation = MascotaResponse.class))))
    public List<MascotaResponse> listar(@RequestParam(defaultValue = "true") boolean activos, Authentication authentication) {
        return service.listar(authentication, activos);
    }

    @GetMapping("/especies")
    @Operation(summary = "Listar especies de mascotas", description = "Catálogo dinámico para construir selectores en el frontend.")
    @ApiResponse(responseCode = "200", description = "Especies disponibles", content = @Content(array = @ArraySchema(schema = @Schema(implementation = EspecieMascotaResponse.class))))
    public List<EspecieMascotaResponse> listarEspecies(Authentication authentication) {
        return service.listarEspecies(authentication);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar mascota", description = "CLIENTE solo puede consultar sus mascotas; personal autorizado puede consultar cualquiera.")
    public MascotaResponse obtener(@PathVariable Long id, Authentication authentication) {
        return service.obtener(id, authentication);
    }

    @PostMapping
    @Operation(summary = "Registrar mascota", description = "CLIENTE usa el propietario del JWT. RECEPCIONISTA y ADMIN deben enviar propietarioId de un CLIENTE activo.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Mascota creada", content = @Content(schema = @Schema(implementation = MascotaResponse.class))),
            @ApiResponse(responseCode = "400", description = "Datos inválidos", content = @Content),
            @ApiResponse(responseCode = "409", description = "Microchip duplicado", content = @Content)
    })
    public ResponseEntity<MascotaResponse> crear(@Valid @RequestBody MascotaRequest request, Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(request, authentication));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar mascota", description = "No permite cambiar el propietario. Requiere la versión actual; las mascotas inactivas no se pueden actualizar y devuelven 409.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Mascota actualizada", content = @Content(schema = @Schema(implementation = MascotaResponse.class))),
            @ApiResponse(responseCode = "400", description = "Datos inválidos", content = @Content),
            @ApiResponse(responseCode = "409", description = "Microchip duplicado, versión desactualizada o mascota inactiva", content = @Content)
    })
    public MascotaResponse actualizar(@PathVariable Long id, @Valid @RequestBody MascotaUpdateRequest request,
            Authentication authentication) {
        return service.actualizar(id, request, authentication);
    }

    @PatchMapping("/{id}/desactivar")
    @Operation(summary = "Desactivar mascota", description = "Baja lógica. RECEPCIONISTA no tiene permiso para esta operación.")
    @ApiResponse(responseCode = "204", description = "Mascota desactivada")
    public ResponseEntity<Void> desactivar(@PathVariable Long id, Authentication authentication) {
        service.desactivar(id, authentication);
        return ResponseEntity.noContent().build();
    }
}
