package cl.veterinariasanmarcos.veterinaria_backend.dto;

import java.math.BigDecimal;
import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.Data;

@Data
@Schema(description = "Datos de un servicio veterinario.")
public class ServicioRequest {
    @NotBlank @Size(max = 10)
    private String codigo;
    @NotBlank @Size(max = 200)
    private String nombre;
    @NotBlank @Size(max = 100)
    private String categoria;
    @NotEmpty
    private List<@NotBlank @Size(max = 100) String> especies;
    @NotNull @Positive
    private Integer duracionMinutos;
    @NotNull @DecimalMin(value = "0.01") @Digits(integer = 10, fraction = 2)
    private BigDecimal precio;
    @Size(max = 1000)
    private String observaciones;
    @Schema(description = "Indica si requiere coordinación directa con recepción.")
    private Boolean requiereCoordinacion;
}
