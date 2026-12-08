package cl.veterinariasanmarcos.veterinaria_backend.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import cl.veterinariasanmarcos.veterinaria_backend.dto.AtencionClinicaRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.AtencionClinicaResponse;
import cl.veterinariasanmarcos.veterinaria_backend.dto.AtencionClinicaUpdateRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.LineaClinicaAnulacionRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MedicamentoIndicadoCorrectionRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MedicamentoIndicadoResponse;
import cl.veterinariasanmarcos.veterinaria_backend.dto.VacunaAdministradaCorrectionRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.VacunaAdministradaResponse;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MedicamentoIndicadoRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.VacunaAdministradaRequest;
import cl.veterinariasanmarcos.veterinaria_backend.services.AtencionClinicaService;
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
@Tag(name = "Historial clínico", description = "Atenciones, medicamentos y vacunas por mascota.")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Solicitud inválida", content = @Content),
        @ApiResponse(responseCode = "401", description = "Autenticación ausente o inválida", content = @Content),
        @ApiResponse(responseCode = "403", description = "Rol sin permisos", content = @Content),
        @ApiResponse(responseCode = "404", description = "Recurso inexistente o ajeno", content = @Content),
        @ApiResponse(responseCode = "409", description = "Conflicto clínico o de versión", content = @Content),
        @ApiResponse(responseCode = "503", description = "Servicio temporalmente no disponible", content = @Content)
})
public class AtencionClinicaController {
    private final AtencionClinicaService service;

    public AtencionClinicaController(AtencionClinicaService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/mascotas/{mascotaId}/historial")
    @Operation(summary = "Consultar historial clínico", description = "CLIENTE consulta únicamente el historial de su mascota; personal autorizado puede consultar cualquier mascota.")
    @ApiResponse(responseCode = "200", description = "Historial clínico", content = @Content(array = @ArraySchema(schema = @Schema(implementation = AtencionClinicaResponse.class))))
    public List<AtencionClinicaResponse> historial(@PathVariable Long mascotaId,
            Authentication authentication) {
        return service.listarHistorial(mascotaId, authentication);
    }

    @GetMapping("/api/v1/mascotas/{mascotaId}/vacunas")
    @Operation(summary = "Consultar vacunas de una mascota", description = "Devuelve vacunas administradas ordenadas por fecha e identificador.")
    @ApiResponse(responseCode = "200", description = "Vacunas administradas", content = @Content(array = @ArraySchema(schema = @Schema(implementation = VacunaAdministradaResponse.class))))
    public List<VacunaAdministradaResponse> vacunas(@PathVariable Long mascotaId,
            Authentication authentication) {
        return service.listarVacunas(mascotaId, authentication);
    }

    @PostMapping("/api/v1/mascotas/{mascotaId}/atenciones")
    @Operation(summary = "Registrar atención clínica", description = "Registra una atención con mascota activa. La solicitud asociada, si existe, debe estar COMPLETADA y pertenecer a la mascota.")
    @ApiResponse(responseCode = "201", description = "Atención creada", content = @Content(schema = @Schema(implementation = AtencionClinicaResponse.class)))
    public ResponseEntity<AtencionClinicaResponse> registrar(@PathVariable Long mascotaId,
            @Valid @RequestBody AtencionClinicaRequest request, Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.registrar(mascotaId, request, authentication));
    }

    @GetMapping("/api/v1/atenciones/{atencionId}")
    @Operation(summary = "Consultar atención clínica", description = "CLIENTE solo puede consultar atenciones de sus propias mascotas.")
    @ApiResponse(responseCode = "200", description = "Atención encontrada", content = @Content(schema = @Schema(implementation = AtencionClinicaResponse.class)))
    public AtencionClinicaResponse obtener(@PathVariable Long atencionId,
            Authentication authentication) {
        return service.obtener(atencionId, authentication);
    }

    @PutMapping("/api/v1/atenciones/{atencionId}")
    @Operation(summary = "Actualizar atención clínica", description = "ADMIN y RECEPCIONISTA pueden actualizar campos clínicos usando la versión actual.")
    @ApiResponse(responseCode = "200", description = "Atención actualizada", content = @Content(schema = @Schema(implementation = AtencionClinicaResponse.class)))
    public AtencionClinicaResponse actualizar(@PathVariable Long atencionId,
            @Valid @RequestBody AtencionClinicaUpdateRequest request, Authentication authentication) {
        return service.actualizar(atencionId, request, authentication);
    }

    @PostMapping("/api/v1/atenciones/{atencionId}/medicamentos")
    @Operation(summary = "Agregar medicamento indicado", description = "Agrega una línea histórica independiente del catálogo comercial.")
    @ApiResponse(responseCode = "201", description = "Medicamento agregado", content = @Content(schema = @Schema(implementation = MedicamentoIndicadoResponse.class)))
    public ResponseEntity<MedicamentoIndicadoResponse> agregarMedicamento(@PathVariable Long atencionId,
            @Valid @RequestBody MedicamentoIndicadoRequest request, Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.agregarMedicamento(atencionId, request, authentication));
    }

    @PostMapping("/api/v1/atenciones/{atencionId}/vacunas")
    @Operation(summary = "Agregar vacuna administrada", description = "Agrega una vacuna con fechas clínicas históricas, sin modificar productos ni stock.")
    @ApiResponse(responseCode = "201", description = "Vacuna agregada", content = @Content(schema = @Schema(implementation = VacunaAdministradaResponse.class)))
    public ResponseEntity<VacunaAdministradaResponse> agregarVacuna(@PathVariable Long atencionId,
            @Valid @RequestBody VacunaAdministradaRequest request, Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.agregarVacuna(atencionId, request, authentication));
    }

    @PatchMapping("/api/v1/atenciones/{atencionId}/medicamentos/{medicamentoId}/anular")
    @Operation(summary = "Anular medicamento indicado", description = "Anula lógicamente la línea y conserva su trazabilidad.")
    @ApiResponse(responseCode = "200", description = "Medicamento anulado", content = @Content(schema = @Schema(implementation = MedicamentoIndicadoResponse.class)))
    public MedicamentoIndicadoResponse anularMedicamento(@PathVariable Long atencionId,
            @PathVariable Long medicamentoId, @Valid @RequestBody LineaClinicaAnulacionRequest request,
            Authentication authentication) {
        return service.anularMedicamento(atencionId, medicamentoId, request, authentication);
    }

    @PatchMapping("/api/v1/atenciones/{atencionId}/vacunas/{vacunaId}/anular")
    @Operation(summary = "Anular vacuna administrada", description = "Anula lógicamente la línea y conserva su trazabilidad.")
    @ApiResponse(responseCode = "200", description = "Vacuna anulada", content = @Content(schema = @Schema(implementation = VacunaAdministradaResponse.class)))
    public VacunaAdministradaResponse anularVacuna(@PathVariable Long atencionId,
            @PathVariable Long vacunaId, @Valid @RequestBody LineaClinicaAnulacionRequest request,
            Authentication authentication) {
        return service.anularVacuna(atencionId, vacunaId, request, authentication);
    }

    @PostMapping("/api/v1/atenciones/{atencionId}/medicamentos/{medicamentoId}/correcciones")
    @Operation(summary = "Corregir medicamento indicado", description = "Anula el original y crea un reemplazo trazable en una única operación transaccional.")
    @ApiResponse(responseCode = "201", description = "Corrección creada", content = @Content(schema = @Schema(implementation = MedicamentoIndicadoResponse.class)))
    public ResponseEntity<MedicamentoIndicadoResponse> corregirMedicamento(@PathVariable Long atencionId,
            @PathVariable Long medicamentoId, @Valid @RequestBody MedicamentoIndicadoCorrectionRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.corregirMedicamento(atencionId, medicamentoId, request, authentication));
    }

    @PostMapping("/api/v1/atenciones/{atencionId}/vacunas/{vacunaId}/correcciones")
    @Operation(summary = "Corregir vacuna administrada", description = "Anula el original y crea un reemplazo trazable en una única operación transaccional.")
    @ApiResponse(responseCode = "201", description = "Corrección creada", content = @Content(schema = @Schema(implementation = VacunaAdministradaResponse.class)))
    public ResponseEntity<VacunaAdministradaResponse> corregirVacuna(@PathVariable Long atencionId,
            @PathVariable Long vacunaId, @Valid @RequestBody VacunaAdministradaCorrectionRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.corregirVacuna(atencionId, vacunaId, request, authentication));
    }
}
