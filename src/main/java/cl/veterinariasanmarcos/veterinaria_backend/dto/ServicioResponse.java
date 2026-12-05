package cl.veterinariasanmarcos.veterinaria_backend.dto;

import java.math.BigDecimal;
import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
@Schema(description = "Servicio veterinario del catálogo.")
public class ServicioResponse {
    private Long id;
    private String codigo;
    private String nombre;
    private String categoria;
    private List<String> especies;
    private Integer duracionMinutos;
    private BigDecimal precio;
    private String observaciones;
    private Boolean activo;
    private Boolean requiereCoordinacion;
}
