package cl.veterinariasanmarcos.veterinaria_backend.integration;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MercadoPagoEstadoTest {

    private static final BigDecimal TOTAL =
        new BigDecimal("37800");

    private Map<String, Object> respuesta() {
        Map<String, Object> datos = new HashMap<>();

        datos.put("id", "ORDTST123");
        datos.put("external_reference", "VSM-PRUEBA");
        datos.put("type", "online");
        datos.put("processing_mode", "manual");
        datos.put("currency", "CLP");
        datos.put("country_code", "CHL");
        datos.put("total_amount", "37800");
        datos.put("status", "created");

        return datos;
    }

    private MercadoPagoEstado validar(
            Map<String, Object> datos) {
        return MercadoPagoEstado.validar(
            datos, "ORDTST123", "VSM-PRUEBA", TOTAL
        );
    }

    @Test
    void aceptaOrdenPendienteSinImportePagado() {
        var estado = validar(respuesta());

        assertNull(estado.montoPagado());
        assertFalse(estado.acreditado(TOTAL));
        assertFalse(estado.canceladoSinPago());
    }

    @Test
    void noAcreditaPagoSinImporteConfirmado() {
        var datos = respuesta();
        datos.put("status", "processed");
        datos.put("status_detail", "accredited");

        assertFalse(validar(datos).acreditado(TOTAL));
    }

    @Test
    void noConfirmaCancelacionSinImporte() {
        var datos = respuesta();
        datos.put("status", "canceled");

        assertFalse(validar(datos).canceladoSinPago());
    }

    @Test
    void acreditaPagoCompleto() {
        var datos = respuesta();
        datos.put("status", "processed");
        datos.put("status_detail", "accredited");
        datos.put("total_paid_amount", "37800");

        assertTrue(validar(datos).acreditado(TOTAL));
    }

    @Test
    void reconoceCancelacionSinPago() {
        var datos = respuesta();
        datos.put("status", "canceled");
        datos.put("status_detail", "canceled");
        datos.put("total_paid_amount", "0");

        assertTrue(validar(datos).canceladoSinPago());
    }

    @Test
    void rechazaImportePagadoNegativo() {
        var datos = respuesta();
        datos.put("total_paid_amount", "-1");

        assertThrows(
            IllegalStateException.class,
            () -> validar(datos)
        );
    }

    @Test
    void rechazaImportePagadoSuperiorAlTotal() {
        var datos = respuesta();
        datos.put("total_paid_amount", "40000");

        assertThrows(
            IllegalStateException.class,
            () -> validar(datos)
        );
    }

    @Test
    void reconoceCancelacionRealSinImporte() {
        var datos = respuesta();
        datos.put("status", "canceled");
        datos.put("status_detail", "canceled");

        var estado = validar(datos);

        assertNull(estado.montoPagado());
        assertTrue(estado.canceladoSinPago());
        assertFalse(estado.acreditado(TOTAL));
    }

    @Test
    void noConfirmaTransaccionCanceladaSinImporte() {
        var datos = respuesta();
        datos.put("status", "canceled");
        datos.put("status_detail", "canceled_transaction");

        assertFalse(validar(datos).canceladoSinPago());
    }

    @Test
    void noLiberaStockConImportePagadoPositivo() {
        var datos = respuesta();
        datos.put("status", "canceled");
        datos.put("status_detail", "canceled");
        datos.put("total_paid_amount", "18900");

        assertFalse(validar(datos).canceladoSinPago());
    }

    @Test
    void rechazaCancelacionConDetalleDesconocido() {
        var datos = respuesta();
        datos.put("status", "canceled");
        datos.put("status_detail", "unknown");
        datos.put("total_paid_amount", "0");

        assertFalse(validar(datos).canceladoSinPago());
    }
}
