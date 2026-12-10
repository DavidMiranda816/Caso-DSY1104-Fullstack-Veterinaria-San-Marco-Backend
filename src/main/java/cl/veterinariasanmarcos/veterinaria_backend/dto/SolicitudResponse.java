package cl.veterinariasanmarcos.veterinaria_backend.dto;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "Solicitud de cita; no expone la entidad de usuario ni la versión interna.")
public class SolicitudResponse {
    @Schema(example = "15")
    private Long id;
    @Schema(example = "CITA", allowableValues = {"CITA"})
    private String tipo;
    @Schema(example = "101")
    private Long clienteId;
    @Schema(example = "Cuenta 101")
    private String clienteNombre;
    @Schema(example = "cuenta-101@ejemplo.cl")
    private String clienteCorreo;
    private Long mascotaId;
    @Schema(example = "Firulais")
    private String mascota;
    private Long servicioId;
    private String servicio;
    private java.math.BigDecimal precioHistorico;
    private Integer duracionReservadaMinutos;
    @Schema(example = "Consulta general: Control anual")
    private String motivo;
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    @Schema(example = "2099-11-22T10:30:00")
    private LocalDateTime fechaHora;
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime fechaHoraFin;
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    @Schema(example = "2026-11-26T10:00:00")
    private LocalDateTime fechaCreacion;
    @Schema(example = "PENDIENTE")
    private EstadoSolicitud estado;
    @Schema(example = "NUEVA", allowableValues = {"NUEVA", "HISTORICA"})
    private String origen;
}
