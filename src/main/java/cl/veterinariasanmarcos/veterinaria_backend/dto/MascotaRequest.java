package cl.veterinariasanmarcos.veterinaria_backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import cl.veterinariasanmarcos.veterinaria_backend.model.SexoMascota;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "Datos para registrar una mascota. En CLIENTE el propietario se obtiene del JWT; RECEPCIONISTA y ADMIN deben enviar propietarioId.")
public class MascotaRequest {
    @NotBlank
    @Size(max = 100)
    private String nombre;

    @NotBlank
    @Size(max = 30)
    private String especie;

    @Size(max = 100)
    private String raza;

    private SexoMascota sexo = SexoMascota.DESCONOCIDO;

    private LocalDate fechaNacimiento;

    @Positive
    @Digits(integer = 6, fraction = 2)
    private BigDecimal pesoKg;

    @Size(max = 50)
    private String numeroMicrochip;

    @Schema(description = "Solo requerido por RECEPCIONISTA o ADMIN al registrar.")
    private Long propietarioId;
}
