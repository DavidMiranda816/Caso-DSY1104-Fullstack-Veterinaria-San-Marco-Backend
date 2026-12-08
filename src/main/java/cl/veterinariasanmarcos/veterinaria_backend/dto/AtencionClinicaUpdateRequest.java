package cl.veterinariasanmarcos.veterinaria_backend.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "Campos clínicos editables de una atención. Las relaciones y colecciones no se reemplazan aquí.")
public class AtencionClinicaUpdateRequest {
    @NotNull
    @PositiveOrZero
    private Long version;

    @NotNull
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime fechaAtencion;

    @NotBlank
    @Size(max = 500)
    private String motivoConsulta;

    @NotBlank
    @Size(max = 4000)
    private String diagnostico;

    @Size(max = 4000)
    private String tratamiento;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate proximoControl;

    @Size(max = 4000)
    private String observaciones;
}
