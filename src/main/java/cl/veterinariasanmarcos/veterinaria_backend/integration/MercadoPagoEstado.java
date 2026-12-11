package cl.veterinariasanmarcos.veterinaria_backend.integration;

import java.math.BigDecimal;
import java.util.Map;

public record MercadoPagoEstado(
        String estado,
        String detalle,
        BigDecimal montoPagado) {

    public static MercadoPagoEstado validar(
            Map<?, ?> datos,
            String ordenEsperada,
            String referenciaEsperada,
            BigDecimal totalEsperado) {

        if (datos == null
                || !ordenEsperada.equals(datos.get("id"))
                || !referenciaEsperada.equals(datos.get("external_reference"))
                || !"online".equals(datos.get("type"))
                || !"manual".equals(datos.get("processing_mode"))
                || !"CLP".equals(datos.get("currency"))
                || !"CHL".equals(datos.get("country_code"))) {

            throw new IllegalStateException(
                "La orden consultada no coincide"
            );
        }

        BigDecimal total = new BigDecimal(
            campo(datos, "total_amount")
        );

        BigDecimal pagado =
            datos.get("total_paid_amount") == null
                ? null
                : new BigDecimal(
                    campo(datos, "total_paid_amount")
                );

        if (total.compareTo(totalEsperado) != 0
                || (pagado != null
                    && (pagado.signum() < 0
                        || pagado.compareTo(total) > 0))) {

            throw new IllegalStateException(
                "Monto de la orden incorrecto"
            );
        }

        return new MercadoPagoEstado(
            campo(datos, "status"),
            datos.get("status_detail") == null
                ? null
                : campo(datos, "status_detail"),
            pagado
        );
    }

    public boolean acreditado(BigDecimal total) {
        return "processed".equals(estado)
            && "accredited".equals(detalle)
            && montoPagado != null
            && montoPagado.compareTo(total) == 0;
    }

    public boolean canceladoSinPago() {
        return "canceled".equals(estado)
            && "canceled".equals(detalle)
            && (montoPagado == null
                || montoPagado.signum() == 0);
    }

    private static String campo(
            Map<?, ?> datos, String nombre) {

        Object valor = datos.get(nombre);

        if (!(valor instanceof String texto)
                || texto.isBlank()) {

            throw new IllegalStateException(
                "Campo ausente o invalido: " + nombre
            );
        }

        return texto;
    }
}
