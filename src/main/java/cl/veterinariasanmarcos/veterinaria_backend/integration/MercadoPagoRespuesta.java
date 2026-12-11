package cl.veterinariasanmarcos.veterinaria_backend.integration;

import java.math.BigDecimal;
import java.net.URI;
import java.util.Map;

public record MercadoPagoRespuesta(
        String ordenId,
        String checkoutUrl,
        String estado,
        String detalleEstado) {

    public static MercadoPagoRespuesta validarCreacion(
            Map<?, ?> datos,
            String referenciaEsperada,
            BigDecimal totalEsperado) {

        if (datos == null) {
            throw new IllegalStateException("Respuesta vacia");
        }

        if (!referenciaEsperada.equals(datos.get("external_reference"))
                || !"online".equals(datos.get("type"))
                || !"manual".equals(datos.get("processing_mode"))
                || !"CLP".equals(datos.get("currency"))
                || !"CHL".equals(datos.get("country_code"))
                || !"created".equals(datos.get("status"))) {

            throw new IllegalStateException(
                "La orden recibida no coincide con la solicitud"
            );
        }

        BigDecimal total = new BigDecimal(
            campo(datos, "total_amount")
        );

        if (total.compareTo(totalEsperado) != 0) {
            throw new IllegalStateException("Monto incorrecto");
        }

        String id = campo(datos, "id");
        String url = campo(datos, "checkout_url");

        if (!id.startsWith("ORDTST") || id.length() > 100) {
            throw new IllegalStateException(
                "Se esperaba una orden de prueba"
            );
        }

        URI uri = URI.create(url);

        if (!"https".equalsIgnoreCase(uri.getScheme())
                || !"www.mercadopago.cl".equalsIgnoreCase(uri.getHost())
                || uri.getUserInfo() != null
                || (uri.getPort() != -1 && uri.getPort() != 443)
                || url.length() > 2048) {

            throw new IllegalStateException(
                "URL de checkout no permitida"
            );
        }

        return new MercadoPagoRespuesta(
            id,
            url,
            campo(datos, "status"),
            campoOpcional(datos, "status_detail")
        );
    }


    private static String campoOpcional(
            Map<?, ?> datos, String nombre) {

        return datos.get(nombre) == null
            ? null
            : campo(datos, nombre);
    }

    private static String campo(Map<?, ?> datos, String nombre) {
        Object valor = datos.get(nombre);

        if (!(valor instanceof String texto) || texto.isBlank()) {
            throw new IllegalStateException(
                "Campo ausente o invalido: " + nombre
            );
        }

        return texto;
    }
}
