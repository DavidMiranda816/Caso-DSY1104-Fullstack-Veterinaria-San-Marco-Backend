package cl.veterinariasanmarcos.veterinaria_backend.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "Horarios base de atención. No representa disponibilidad real frente a reservas existentes.")
public class DisponibilidadResponse {
    private Long servicioId;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate fecha;
    private String zonaHoraria;
    private Integer duracionMinutos;
    private Boolean requiereCoordinacion;
    @Schema(description = "Indica si existe al menos un horario base válido.")
    private Boolean disponible;
    @Schema(description = "Siempre false en esta etapa; aún no considera solicitudes existentes.")
    private Boolean disponibilidadReal;
    @JsonFormat(pattern = "HH:mm")
    private List<LocalTime> horasInicio;
}
