package cl.veterinariasanmarcos.veterinaria_backend.integration;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MercadoPagoRespuestaTest {

    private static final String ORDEN =
        "ORDTST01KS5AJ6HTK2HRQ3XJ3C2JCKP9";

    private static final String REFERENCIA = "VSM-PRUEBA";

    private static final BigDecimal TOTAL =
        new BigDecimal("37800");

    private Map<String, Object> respuesta() {

        Map<String, Object> datos = new HashMap<>();

        datos.put("id", ORDEN);
        datos.put("type", "online");
        datos.put("processing_mode", "manual");
        datos.put("status", "created");
        datos.put("status_detail", "created");
        datos.put("external_reference", REFERENCIA);
        datos.put("total_amount", "37800");
        datos.put("total_paid_amount", "0");
        datos.put("currency", "CLP");
        datos.put("country_code", "CHL");

        datos.put(
            "checkout_url",
            "https://www.mercadopago.cl/checkout/v1/redirect?order_id="
                + ORDEN
        );

        return datos;
    }

    private MercadoPagoRespuesta validar(
            Map<String, Object> datos) {

        return MercadoPagoRespuesta.validarCreacion(
            datos, REFERENCIA, TOTAL
        );
    }

    @Test
    void aceptaRespuestaValidaDePrueba() {

        var resultado = validar(respuesta());

        assertEquals(ORDEN, resultado.ordenId());
        assertEquals("created", resultado.estado());
    }

    @Test
    void rechazaMontoIncorrecto() {

        var datos = respuesta();
        datos.put("total_amount", "1");

        assertThrows(
            IllegalStateException.class,
            () -> validar(datos)
        );
    }

    @Test
    void rechazaReferenciaIncorrecta() {

        var datos = respuesta();
        datos.put("external_reference", "OTRA-COMPRA");

        assertThrows(
            IllegalStateException.class,
            () -> validar(datos)
        );
    }

    @Test
    void rechazaMonedaIncorrecta() {

        var datos = respuesta();
        datos.put("currency", "USD");

        assertThrows(
            IllegalStateException.class,
            () -> validar(datos)
        );
    }

    @Test
    void rechazaOrdenSinPrefijoDePrueba() {

        var datos = respuesta();
        datos.put("id", "ORD123456");

        assertThrows(
            IllegalStateException.class,
            () -> validar(datos)
        );
    }

    @Test
    void rechazaRedireccionExterna() {

        var datos = respuesta();
        datos.put(
            "checkout_url",
            "https://www.mercadopago.cl.example.com/pago"
        );

        assertThrows(
            IllegalStateException.class,
            () -> validar(datos)
        );
    }

    @Test
    void aceptaOrdenCreadaSinCamposOpcionales() {

        var datos = respuesta();

        datos.remove("status_detail");
        datos.remove("total_paid_amount");

        var resultado = validar(datos);

        assertEquals(ORDEN, resultado.ordenId());
        assertEquals("created", resultado.estado());
        assertNull(resultado.detalleEstado());
    }

}
