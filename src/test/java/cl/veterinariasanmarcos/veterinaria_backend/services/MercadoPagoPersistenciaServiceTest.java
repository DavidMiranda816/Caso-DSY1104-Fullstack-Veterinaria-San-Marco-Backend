package cl.veterinariasanmarcos.veterinaria_backend.services;

import cl.veterinariasanmarcos.veterinaria_backend.model.*;
import cl.veterinariasanmarcos.veterinaria_backend.repository.*;
import cl.veterinariasanmarcos.veterinaria_backend.integration.MercadoPagoEstado;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MercadoPagoPersistenciaServiceTest {

    private CompraService compraService;
    private CompraRepository compras;
    private PagoMercadoPagoRepository pagos;
    private ProductoRepository productos;

    private MercadoPagoPersistenciaService servicio;

    private Compra compra;
    private PagoMercadoPago pago;
    private Producto producto;

    private static final Long USUARIO = 1L;
    private static final Long COMPRA = 10L;
    private static final String ORDEN = "ORDTST123";
    private static final BigDecimal TOTAL =
        new BigDecimal("37800");

    @BeforeEach
    void preparar() {

        compraService = mock(CompraService.class);
        compras = mock(CompraRepository.class);
        pagos = mock(PagoMercadoPagoRepository.class);
        productos = mock(ProductoRepository.class);

        servicio = new MercadoPagoPersistenciaService(
            compraService, compras, pagos, productos
        );

        Usuario usuario = new Usuario();
        usuario.setId(USUARIO);

        compra = new Compra();
        compra.setId(COMPRA);
        compra.setUsuario(usuario);
        compra.setTotal(TOTAL);
        compra.setEstado("PENDIENTE");
        compra.setEstadoPago("PENDIENTE");

        DetalleCompra detalle = new DetalleCompra();
        detalle.setProductoId("5");
        detalle.setCantidad(2);

        compra.agregar(detalle);

        pago = new PagoMercadoPago();
        pago.setCompra(compra);
        pago.setOrdenMpId(ORDEN);
        pago.setEstado("CREADA");

        producto = new Producto();
        producto.setId(5L);
        producto.setStock(18);

        when(pagos.bloquearPorCompraId(COMPRA))
            .thenReturn(Optional.of(pago));

        when(productos.buscarParaCompra(5L))
            .thenReturn(Optional.of(producto));
    }

    private MercadoPagoEstado cancelado() {
        return new MercadoPagoEstado(
            "canceled",
            "canceled",
            BigDecimal.ZERO
        );
    }

    @Test
    void acreditaPagoCompletoSinModificarStock() {

        servicio.actualizarEstado(
            USUARIO, COMPRA, ORDEN,
            new MercadoPagoEstado(
                "processed", "accredited", TOTAL
            )
        );

        assertEquals("PAGADA", pago.getEstado());
        assertEquals("PAGADO", compra.getEstadoPago());
        assertFalse(pago.isStockLiberado());

        verifyNoInteractions(productos);
        verify(compras).save(compra);
        verify(pagos).save(pago);
    }

    @Test
    void cancelacionRecuperaInventario() {

        servicio.actualizarEstado(
            USUARIO, COMPRA, ORDEN, cancelado()
        );

        assertEquals(20, producto.getStock());
        assertEquals("CANCELADA", pago.getEstado());
        assertEquals("CANCELADO", compra.getEstado());
        assertEquals("CANCELADO", compra.getEstadoPago());
        assertTrue(pago.isStockLiberado());

        verify(productos).save(producto);
    }

    @Test
    void cancelacionRepetidaNoDuplicaStock() {

        servicio.actualizarEstado(
            USUARIO, COMPRA, ORDEN, cancelado()
        );

        servicio.actualizarEstado(
            USUARIO, COMPRA, ORDEN, cancelado()
        );

        assertEquals(20, producto.getStock());

        verify(productos, times(1)).save(producto);
    }

    @Test
    void rechazaCompraDeOtroUsuario() {

        assertThrows(
            ApplicationException.class,
            () -> servicio.actualizarEstado(
                999L, COMPRA, ORDEN, cancelado()
            )
        );

        assertEquals("CREADA", pago.getEstado());

        verifyNoInteractions(productos, compras);
        verify(pagos, never()).save(any());
    }

    @Test
    void rechazaOrdenIncorrecta() {

        assertThrows(
            ApplicationException.class,
            () -> servicio.actualizarEstado(
                USUARIO, COMPRA, "OTRA-ORDEN", cancelado()
            )
        );

        verifyNoInteractions(productos, compras);
        verify(pagos, never()).save(any());
    }

    @Test
    void estadoPendienteConservaReserva() {

        servicio.actualizarEstado(
            USUARIO, COMPRA, ORDEN,
            new MercadoPagoEstado(
                "created", "created", BigDecimal.ZERO
            )
        );

        assertEquals("CREADA", pago.getEstado());
        assertEquals(18, producto.getStock());
        assertFalse(pago.isStockLiberado());

        verifyNoInteractions(productos, compras);
        verify(pagos, never()).save(any());
    }

    @Test
    void pagoParcialNoSeMarcaComoPagado() {

        servicio.actualizarEstado(
            USUARIO, COMPRA, ORDEN,
            new MercadoPagoEstado(
                "processed",
                "accredited",
                new BigDecimal("100")
            )
        );

        assertEquals("CREADA", pago.getEstado());
        assertEquals("PENDIENTE", compra.getEstadoPago());

        verifyNoInteractions(productos, compras);
        verify(pagos, never()).save(any());
    }

    @Test
    void pagoAcreditadoNoLiberaInventario() {

        pago.setEstado("PAGADA");
        compra.setEstadoPago("PAGADO");

        servicio.actualizarEstado(
            USUARIO, COMPRA, ORDEN, cancelado()
        );

        assertEquals("PAGADA", pago.getEstado());
        assertEquals(18, producto.getStock());

        verifyNoInteractions(productos, compras);
        verify(pagos, never()).save(any());
    }
}
