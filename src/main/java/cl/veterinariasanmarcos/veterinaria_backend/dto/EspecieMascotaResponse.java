package cl.veterinariasanmarcos.veterinaria_backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
@Schema(description = "Especie válida para registrar una mascota.")
public class EspecieMascotaResponse {
    private Long id;
    private String codigo;
}
