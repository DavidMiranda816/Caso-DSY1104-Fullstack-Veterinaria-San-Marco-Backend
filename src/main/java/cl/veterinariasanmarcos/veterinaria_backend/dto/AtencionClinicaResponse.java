package cl.veterinariasanmarcos.veterinaria_backend.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AtencionClinicaResponse {
    private Long id;
    private Long mascotaId;
    private String mascotaNombre;
    private Long solicitudId;
    private LocalDateTime fechaAtencion;
    private String motivoConsulta;
    private String diagnostico;
    private String tratamiento;
    private LocalDate proximoControl;
    private String observaciones;
    private Long registradoPorUsuarioId;
    private Long actualizadoPorUsuarioId;
    private LocalDateTime fechaCreacion;
    private LocalDateTime fechaActualizacion;
    private Long version;
    private List<MedicamentoIndicadoResponse> medicamentos;
    private List<VacunaAdministradaResponse> vacunas;
}
