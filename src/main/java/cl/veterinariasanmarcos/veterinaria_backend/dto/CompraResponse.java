package cl.veterinariasanmarcos.veterinaria_backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record CompraResponse(
    Long id,
    LocalDateTime fecha,
    String estado,
    BigDecimal total,
    boolean preciosVerificados,
    List<Detalle> detalles
) {
    public record Detalle(
        String productoId,
        String nombre,
        Integer cantidad,
        BigDecimal precioUnitario,
        BigDecimal subtotal
    ) {}
}
