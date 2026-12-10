package cl.veterinariasanmarcos.veterinaria_backend.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudEstadoRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudResponse;
import cl.veterinariasanmarcos.veterinaria_backend.services.SolicitudService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/solicitudes")
@Tag(name = "Solicitudes de citas", description = "Citas veterinarias con hora local del servidor.")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
        @ApiResponse(responseCode = "401", description = "Autenticación ausente o inválida", content = @Content),
        @ApiResponse(responseCode = "403", description = "Rol sin permisos", content = @Content)
})
public class SolicitudController {
    private final SolicitudService solicitudService;

    public SolicitudController(SolicitudService solicitudService) {
        this.solicitudService = solicitudService;
    }

    @PostMapping
    @Operation(summary = "Crear una cita", description = "Solo CLIENTE. mascotaId y servicioId son obligatorios; el propietario se obtiene del JWT. El servidor calcula precio, duración, fechaHoraFin y estado PENDIENTE. Se validan compatibilidad, coordinación, horario y ocupación real de la agenda.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
                    content = @Content(schema = @Schema(implementation = SolicitudRequest.class),
                            examples = @ExampleObject(value = """
                                    {"mascotaId":1,"servicioId":2,"fechaHora":"2099-11-22T10:30:00","motivo":"Consulta general: Control anual"}
                                    """))))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cita creada",
                    content = @Content(schema = @Schema(implementation = SolicitudResponse.class))),
            @ApiResponse(responseCode = "400", description = "Campos inválidos o fecha no futura",
                    content = @Content(examples = @ExampleObject(value = "{\"mensaje\":\"Datos de entrada inválidos\"}"))),
            @ApiResponse(responseCode = "404", description = "Mascota o servicio inexistente, inactivo o no perteneciente al cliente",
                    content = @Content),
            @ApiResponse(responseCode = "409", description = "Incompatibilidad, coordinación requerida o horario ocupado",
                    content = @Content(examples = @ExampleObject(value = "{\"mensaje\":\"El horario seleccionado ya no está disponible. Seleccione otro horario.\"}")))
    })
    public ResponseEntity<SolicitudResponse> crear(@Valid @RequestBody SolicitudRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(solicitudService.crear(request, idUsuario(authentication)));
    }

    @GetMapping
    @Operation(summary = "Listar citas", description = "CLIENTE ve solo sus citas; RECEPCIONISTA y ADMIN ven todas. Orden por fecha e ID ascendente.")
    @ApiResponse(responseCode = "200", description = "Listado de citas, posiblemente vacío",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = SolicitudResponse.class))))
    public List<SolicitudResponse> listar(Authentication authentication) {
        if (esCliente(authentication)) {
            return solicitudService.listarPorCliente(idUsuario(authentication));
        }
        return solicitudService.listarTodas();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar una cita", description = "CLIENTE solo puede consultar sus propias citas; RECEPCIONISTA y ADMIN pueden consultar cualquiera.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cita encontrada",
                    content = @Content(schema = @Schema(implementation = SolicitudResponse.class))),
            @ApiResponse(responseCode = "404", description = "Solicitud inexistente o ajena al cliente",
                    content = @Content(examples = @ExampleObject(value = "{\"mensaje\":\"Solicitud no encontrada\"}")))
    })
    public SolicitudResponse obtenerPorId(@PathVariable Long id, Authentication authentication) {
        if (esCliente(authentication)) {
            return solicitudService.obtenerPorIdDeCliente(id, idUsuario(authentication));
        }
        return solicitudService.obtenerPorId(id);
    }

    @PatchMapping("/{id}/estado")
    @Operation(summary = "Cambiar estado o reprogramar una cita",
            description = "Solo RECEPCIONISTA o ADMIN. Completar requiere CONFIRMADA. Repetir estado o realizar una transición incompatible devuelve 409. "
                    + "@Version protege escrituras concurrentes; sin versión enviada por el cliente no se detectan todas las vistas desactualizadas.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
                    content = @Content(schema = @Schema(implementation = SolicitudEstadoRequest.class), examples = {
                            @ExampleObject(name = "Confirmar", value = "{\"estado\":\"CONFIRMADA\"}"),
                            @ExampleObject(name = "Reprogramar", value = "{\"estado\":\"REPROGRAMADA\",\"fechaHora\":\"2099-12-10T11:45\"}")
                    })))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cita actualizada",
                    content = @Content(schema = @Schema(implementation = SolicitudResponse.class))),
            @ApiResponse(responseCode = "400", description = "Estado ilegible, fecha no futura o fechaHora fuera de reprogramación",
                    content = @Content(examples = @ExampleObject(value = "{\"mensaje\":\"fechaHora solo se admite al reprogramar\"}"))),
            @ApiResponse(responseCode = "404", description = "Solicitud inexistente", content = @Content),
            @ApiResponse(responseCode = "409", description = "Transición incompatible o conflicto concurrente",
                    content = @Content(examples = @ExampleObject(value = "{\"mensaje\":\"La solicitud solo puede completarse cuando está CONFIRMADA\"}")))
    })
    public SolicitudResponse cambiarEstado(
            @PathVariable Long id,
            @Valid @RequestBody SolicitudEstadoRequest request) {
        return solicitudService.cambiarEstado(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Cancelar una cita administrativamente", description = "Solo ADMIN. Cancela lógicamente la solicitud, conserva su historial y comprobante, y libera su horario. La operación es idempotente para solicitudes ya CANCELADA.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Solicitud cancelada o ya cancelada", content = @Content),
            @ApiResponse(responseCode = "404", description = "Solicitud inexistente", content = @Content),
            @ApiResponse(responseCode = "409", description = "La solicitud está completada o cambió durante la operación",
                    content = @Content(examples = @ExampleObject(value = "{\"mensaje\":\"No se puede cancelar una solicitud en estado COMPLETADA\"}")))
    })
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        solicitudService.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    private Long idUsuario(Authentication authentication) {
        return Long.valueOf(authentication.getName());
    }

    private boolean esCliente(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_CLIENTE"));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> manejarJsonInvalido(HttpMessageNotReadableException exception) {
        return ResponseEntity.badRequest()
                .body(Map.of("mensaje", "El cuerpo JSON, el estado o la fecha tienen un formato inválido"));
    }
}
