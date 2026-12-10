package cl.veterinariasanmarcos.veterinaria_backend.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "Datos para registrar una atención clínica. La identidad del usuario se obtiene del contexto autenticado.")
public class AtencionClinicaRequest {
    @Positive
    private Long solicitudId;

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

    @Valid
    private List<MedicamentoIndicadoRequest> medicamentos = new ArrayList<>();

    @Valid
    private List<VacunaAdministradaRequest> vacunas = new ArrayList<>();
}
