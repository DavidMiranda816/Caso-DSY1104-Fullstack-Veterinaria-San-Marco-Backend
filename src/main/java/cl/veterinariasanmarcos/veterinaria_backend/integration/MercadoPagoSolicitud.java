package cl.veterinariasanmarcos.veterinaria_backend.integration;

import cl.veterinariasanmarcos.veterinaria_backend.dto.CompraResponse;
import java.math.BigDecimal;
import java.util.Map;
import java.util.LinkedHashMap;

public final class MercadoPagoSolicitud {

    private MercadoPagoSolicitud() {}

    public static Map<String, Object> crear(
            CompraResponse compra,
            String referenciaExterna,
            String correoComprador) {

        var items = compra.detalles().stream()
            .map(detalle -> Map.<String, Object>of(
                "title", detalle.nombre(),
                "quantity", detalle.cantidad(),
                "unit_price", monto(detalle.precioUnitario())
            ))
            .toList();

        BigDecimal totalCalculado = compra.detalles().stream()
            .map(detalle -> detalle.precioUnitario()
                .multiply(BigDecimal.valueOf(detalle.cantidad())))
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (!compra.preciosVerificados()
                || totalCalculado.compareTo(compra.total()) != 0
                || items.isEmpty()) {
            throw new IllegalArgumentException(
                "La compra no tiene precios validos"
            );
        }

        if (correoComprador == null || correoComprador.isBlank()) {
            throw new IllegalArgumentException(
                "Falta el correo del comprador"
            );
        }

        Map<String, Object> solicitud = new LinkedHashMap<>();

        solicitud.put("type", "online");
        solicitud.put("processing_mode", "manual");
        solicitud.put("total_amount", monto(compra.total()));
        solicitud.put("external_reference", referenciaExterna);
        solicitud.put("payer", Map.of("email", correoComprador));
        solicitud.put("items", items);

        return solicitud;
    }

    private static String monto(BigDecimal valor) {

        if (valor == null || valor.signum() <= 0) {
            throw new IllegalArgumentException("Monto invalido");
        }

        return valor.toBigIntegerExact().toString();
    }
}
