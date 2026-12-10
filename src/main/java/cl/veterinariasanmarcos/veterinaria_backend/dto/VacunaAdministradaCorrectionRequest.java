package cl.veterinariasanmarcos.veterinaria_backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class VacunaAdministradaCorrectionRequest {
    @NotNull
    @PositiveOrZero
    private Long version;

    @NotBlank
    @Size(max = 500)
    private String motivoAnulacion;

    @Valid
    @NotNull
    private VacunaAdministradaRequest reemplazo;
}
