package cl.veterinariasanmarcos.veterinaria_backend.dto;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "Datos históricos de una vacuna administrada.")
public class VacunaAdministradaRequest {
    @NotBlank
    @Size(max = 200)
    private String nombreHistorico;

    @Size(max = 100)
    private String codigoHistorico;

    @NotNull
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate fechaAdministracion;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate proximaDosis;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate vencimientoProducto;

    @Size(max = 100)
    private String lote;

    @Size(max = 100)
    private String dosis;

    @Size(max = 4000)
    private String observaciones;
}
