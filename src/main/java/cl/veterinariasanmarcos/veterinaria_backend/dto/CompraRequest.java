package cl.veterinariasanmarcos.veterinaria_backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;

public record CompraRequest(
    @NotEmpty
    @Size(max = 100)
    List<@NotNull @Valid Detalle> detalles,
    cl.veterinariasanmarcos.veterinaria_backend.model.MedioPago medioPago
) {
    public CompraRequest(List<Detalle> detalles) { this(detalles, null); }
    public record Detalle(
        @NotBlank
        @Size(max = 64)
        @Pattern(regexp = "[A-Za-z0-9_-]+")
        String productoId,

        @Size(max = 200)
        String nombre,

        @NotNull
        @Min(1)
        @Max(1000)
        Integer cantidad,

        @DecimalMin("0.01")
        @Digits(integer = 10, fraction = 2)
        BigDecimal precioUnitario
    ) {}
}
