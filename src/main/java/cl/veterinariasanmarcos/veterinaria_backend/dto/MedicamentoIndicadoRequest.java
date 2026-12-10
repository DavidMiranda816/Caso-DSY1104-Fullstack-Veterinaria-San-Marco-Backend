package cl.veterinariasanmarcos.veterinaria_backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "Datos clínicos históricos de un medicamento indicado.")
public class MedicamentoIndicadoRequest {
    @NotBlank
    @Size(max = 200)
    private String nombreHistorico;

    @Size(max = 200)
    private String principioActivo;

    @Size(max = 100)
    private String dosis;

    @Size(max = 100)
    private String frecuencia;

    @Size(max = 100)
    private String viaAdministracion;

    @Size(max = 100)
    private String duracion;

    @Size(max = 4000)
    private String indicaciones;
}
