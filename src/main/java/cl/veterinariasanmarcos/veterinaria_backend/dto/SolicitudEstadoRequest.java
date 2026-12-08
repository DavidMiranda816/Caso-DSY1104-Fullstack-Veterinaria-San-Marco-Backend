package cl.veterinariasanmarcos.veterinaria_backend.dto;

import java.time.LocalDateTime;

import cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "Cambio de estado. fechaHora es obligatoria solo para REPROGRAMADA.")
public class SolicitudEstadoRequest {

    @NotNull
    @Schema(example = "CONFIRMADA", requiredMode = Schema.RequiredMode.REQUIRED)
    private EstadoSolicitud estado;

    @Schema(description = "Nueva fecha futura interpretada en la zona horaria del servidor; no se admite para otros estados.",
            example = "2099-12-10T11:45")
    private LocalDateTime fechaHora;
}
