package cl.veterinariasanmarcos.veterinaria_backend.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.dto.ReporteAdministrativoResponse;
import cl.veterinariasanmarcos.veterinaria_backend.services.ReporteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/reportes")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Reportes", description = "Indicadores administrativos de citas, compras e inventario.")
public class ReporteController {

    private final ReporteService reporteService;

    public ReporteController(ReporteService reporteService) {
        this.reporteService = reporteService;
    }

    @GetMapping
    @Operation(
            summary = "Generar reporte administrativo",
            description = "Devuelve indicadores de solicitudes, compras e inventario. "
                    + "Las fechas filtran solicitudes por fecha de creación y compras por "
                    + "fecha de compra; el inventario siempre representa el estado actual.")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Reporte generado",
                    content = @Content(schema = @Schema(
                            implementation = ReporteAdministrativoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Período de fechas inválido"),
            @ApiResponse(responseCode = "401", description = "Sesión inválida"),
            @ApiResponse(responseCode = "403", description = "Permiso denegado")
    })
    public ReporteAdministrativoResponse generar(
            @Parameter(description = "Fecha inicial inclusiva (yyyy-MM-dd).")
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @Parameter(description = "Fecha final inclusiva (yyyy-MM-dd).")
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La fecha desde no puede ser posterior a la fecha hasta");
        }
        return reporteService.generar(desde, hasta);
    }
}
