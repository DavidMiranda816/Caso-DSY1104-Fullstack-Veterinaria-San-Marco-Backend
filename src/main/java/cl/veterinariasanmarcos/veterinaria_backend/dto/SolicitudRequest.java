package cl.veterinariasanmarcos.veterinaria_backend.dto;

import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "Creación de una cita. El cliente y el estado inicial los asigna el servidor.")
public class SolicitudRequest {

    @NotBlank
    @Size(max = 100)
    @Schema(example = "Firulais", maxLength = 100, requiredMode = Schema.RequiredMode.REQUIRED)
    private String mascota;

    @NotNull
    @Schema(description = "Fecha futura interpretada en la zona horaria configurada en el servidor.",
            example = "2099-11-22T10:30", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime fechaHora;

    @NotBlank
    @Size(max = 500)
    @Schema(example = "Consulta general: Control anual", maxLength = 500,
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String motivo;
}
