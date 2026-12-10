package cl.veterinariasanmarcos.veterinaria_backend.dto;

import java.time.LocalDateTime;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class MedicamentoIndicadoResponse {
    private Long id;
    private Long atencionId;
    private String nombreHistorico;
    private String principioActivo;
    private String dosis;
    private String frecuencia;
    private String viaAdministracion;
    private String duracion;
    private String indicaciones;
    private boolean vigente;
    private LocalDateTime fechaAnulacion;
    private Long anuladoPorUsuarioId;
    private String motivoAnulacion;
    private Long referenciaOriginalId;
    private Long registradoPorUsuarioId;
    private Long actualizadoPorUsuarioId;
    private LocalDateTime fechaCreacion;
    private LocalDateTime fechaActualizacion;
    private Long version;
}
