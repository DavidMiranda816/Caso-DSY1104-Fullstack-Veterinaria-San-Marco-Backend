package cl.veterinariasanmarcos.veterinaria_backend.services;

import cl.veterinariasanmarcos.veterinaria_backend.integration.MercadoPagoClient;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;

import cl.veterinariasanmarcos.veterinaria_backend.exception.MercadoPagoException;
import cl.veterinariasanmarcos.veterinaria_backend.dto.CompraRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MercadoPagoServiceTest {

    private MercadoPagoPersistenciaService persistencia;
    private MercadoPagoClient cliente;
    private MercadoPagoService servicio;

    private static final Long USUARIO = 1L;
    private static final Long COMPRA = 10L;
    private static final String ORDEN = "ORDTST123";

    @BeforeEach
    void preparar() {
        persistencia = mock(MercadoPagoPersistenciaService.class);
        cliente = mock(MercadoPagoClient.class);

        servicio = new MercadoPagoService(
            persistencia, cliente
        );
    }

    private MercadoPagoPersistenciaService.Consulta consulta(
            String estado, String estadoPago) {

        return new MercadoPagoPersistenciaService.Consulta(
            COMPRA,
            ORDEN,
            "VSM-PRUEBA",
            new BigDecimal("37800"),
            estado,
            estadoPago
        );
    }

    @Test
    void consultaPagoAcreditadoSinLlamadaExterna() {

        when(persistencia.consultar(USUARIO, COMPRA))
            .thenReturn(consulta("PAGADA", "PAGADO"));

        var respuesta = servicio.consultarEstado(
            USUARIO, COMPRA
        );

        assertEquals("PAGADA", respuesta.estado());
        assertEquals("PAGADO", respuesta.estadoPago());

        verifyNoInteractions(cliente);
    }

    @Test
    void cancelarCompraYaCanceladaEsIdempotente() {

        when(persistencia.consultar(USUARIO, COMPRA))
            .thenReturn(consulta("CANCELADA", "CANCELADO"));

        var respuesta = servicio.cancelar(
            USUARIO, COMPRA
        );

        assertEquals("CANCELADA", respuesta.estado());

        verifyNoInteractions(cliente);
    }

    @Test
    void impideCancelarCompraPagada() {

        when(persistencia.consultar(USUARIO, COMPRA))
            .thenReturn(consulta("PAGADA", "PAGADO"));

        assertThrows(
            ApplicationException.class,
            () -> servicio.cancelar(USUARIO, COMPRA)
        );

        verifyNoInteractions(cliente);
    }

    @Test
    void errorDeConexionNoModificaPago() {

        when(persistencia.consultar(USUARIO, COMPRA))
            .thenReturn(consulta("CREADA", "PENDIENTE"));

        when(cliente.consultarOrden(ORDEN))
            .thenThrow(new RestClientException("Timeout"));

        assertThrows(
            ApplicationException.class,
            () -> servicio.consultarEstado(USUARIO, COMPRA)
        );

        verify(persistencia, never()).actualizarEstado(
            anyLong(), anyLong(), anyString(), any()
        );
    }

    @Test
    void compraAjenaNoConsultaMercadoPago() {

        when(persistencia.consultar(999L, COMPRA))
            .thenThrow(new ApplicationException(
                ApplicationException.Type.NOT_FOUND,
                "Compra no disponible"
            ));

        assertThrows(
            ApplicationException.class,
            () -> servicio.consultarEstado(999L, COMPRA)
        );

        verifyNoInteractions(cliente);
    }

    @Test
    void rechazoDeStockTieneCodigoEspecifico() {
        CompraRequest request = mock(CompraRequest.class);

        when(persistencia.preparar(USUARIO, request))
            .thenThrow(new ApplicationException(
                ApplicationException.Type.CONFLICT,
                "Stock insuficiente: Bravecto"
            ));

        var error = assertThrows(
            MercadoPagoException.class,
            () -> servicio.crearOrden(USUARIO, request)
        );

        assertEquals("RESERVA_RECHAZADA", error.getCodigo());
        verifyNoInteractions(cliente);
    }

    @Test
    void conflictoDeClaveNoSeConsideraRechazoDefinitivo() {
        CompraRequest request = mock(CompraRequest.class);

        when(persistencia.preparar(USUARIO, request))
            .thenThrow(new ApplicationException(
                ApplicationException.Type.CONFLICT,
                "La clave de solicitud ya corresponde a otra compra"
            ));

        var error = assertThrows(
            ApplicationException.class,
            () -> servicio.crearOrden(USUARIO, request)
        );

        assertFalse(error instanceof MercadoPagoException);
        verifyNoInteractions(cliente);
    }

    @Test
    void productoNoDisponibleTieneCodigoEspecifico() {
        CompraRequest request = mock(CompraRequest.class);

        when(persistencia.preparar(USUARIO, request))
            .thenThrow(new ApplicationException(
                ApplicationException.Type.NOT_FOUND,
                "Producto no disponible"
            ));

        var error = assertThrows(
            MercadoPagoException.class,
            () -> servicio.crearOrden(USUARIO, request)
        );

        assertEquals("RESERVA_RECHAZADA", error.getCodigo());
        verifyNoInteractions(cliente);
    }
}
