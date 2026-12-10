package cl.veterinariasanmarcos.veterinaria_backend.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class VacunaAdministradaResponse {
    private Long id;
    private Long atencionId;
    private String nombreHistorico;
    private String codigoHistorico;
    private LocalDate fechaAdministracion;
    private LocalDate proximaDosis;
    private LocalDate vencimientoProducto;
    private String lote;
    private String dosis;
    private String observaciones;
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
