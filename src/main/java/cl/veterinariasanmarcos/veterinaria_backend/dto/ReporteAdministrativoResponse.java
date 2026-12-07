package cl.veterinariasanmarcos.veterinaria_backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record ReporteAdministrativoResponse(
        LocalDate desde,
        LocalDate hasta,
        LocalDateTime generadoEn,
        Solicitudes solicitudes,
        Compras compras,
        Inventario inventario) {

    public record Solicitudes(
            long total,
            long pendientes,
            long confirmadas,
            long completadas,
            long canceladas,
            long reprogramadas) {
    }

    public record Compras(
            long cantidad,
            BigDecimal montoDeclarado,
            boolean montosVerificados,
            List<CompraPorEstado> porEstado,
            List<ProductoMasComprado> productosMasComprados) {
    }

    public record CompraPorEstado(String estado, long cantidad) {
    }

    public record ProductoMasComprado(
            String productoId,
            String nombre,
            long unidades,
            BigDecimal montoDeclarado) {
    }

    public record Inventario(
            long productos,
            long unidadesEnStock,
            long productosCriticos,
            int umbralStockCritico,
            BigDecimal valorInventarioReferencial,
            long categorias) {
    }
}
