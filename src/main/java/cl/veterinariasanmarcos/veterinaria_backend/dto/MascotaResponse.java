package cl.veterinariasanmarcos.veterinaria_backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import cl.veterinariasanmarcos.veterinaria_backend.model.SexoMascota;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@Schema(description = "Mascota registrada; no expone la entidad JPA.")
public class MascotaResponse {
    private Long id;
    private Long propietarioId;
    private String propietarioNombre;
    private String propietarioCorreo;
    private String nombre;
    private Long especieId;
    private String especie;
    private String raza;
    private SexoMascota sexo;
    private LocalDate fechaNacimiento;
    private BigDecimal pesoKg;
    private String numeroMicrochip;
    private Boolean activo;
    private LocalDateTime fechaCreacion;
    private LocalDateTime fechaActualizacion;
    private Long version;
}
