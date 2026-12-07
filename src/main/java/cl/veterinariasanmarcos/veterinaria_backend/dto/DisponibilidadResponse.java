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
@Schema(description = "Horarios de disponibilidad real considerando solicitudes que ocupan agenda.")
public class DisponibilidadResponse {
    private Long servicioId;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate fecha;
    private String zonaHoraria;
    private Integer duracionMinutos;
    private Boolean requiereCoordinacion;
    @Schema(description = "Indica si existe al menos un horario disponible.")
    private Boolean disponible;
    @Schema(description = "Indica que la respuesta considera la ocupacion persistida de la agenda.")
    private Boolean disponibilidadReal;
    @JsonFormat(pattern = "HH:mm")
    private List<LocalTime> horasInicio;
}
