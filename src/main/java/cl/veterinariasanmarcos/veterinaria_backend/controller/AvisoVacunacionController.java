package cl.veterinariasanmarcos.veterinaria_backend.controller;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.veterinariasanmarcos.veterinaria_backend.dto.AvisoVacunacionResponse;
import cl.veterinariasanmarcos.veterinaria_backend.services.AvisoVacunacionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@Tag(name = "Vacunación", description = "Avisos dinámicos de próximas dosis registradas.")
@SecurityRequirement(name = "bearerAuth")
public class AvisoVacunacionController {
    private final AvisoVacunacionService service;

    public AvisoVacunacionController(AvisoVacunacionService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/vacunas/avisos")
    @Operation(summary = "Consultar avisos de vacunación",
            description = "CLIENTE ve solo sus mascotas activas; ADMIN y RECEPCIONISTA ven pacientes activos. "
                    + "Usa proximaDosis registrada y la fecha de America/Santiago; no calcula fechas clínicas.")
    @ApiResponse(responseCode = "200", description = "Avisos de vacunación",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = AvisoVacunacionResponse.class))))
    @ApiResponse(responseCode = "401", description = "Autenticación requerida", content = @Content)
    @ApiResponse(responseCode = "403", description = "Rol sin permisos", content = @Content)
    public List<AvisoVacunacionResponse> listar(Authentication authentication) {
        return service.listar(authentication);
    }
}
