package cl.veterinariasanmarcos.veterinaria_backend.services;

import cl.veterinariasanmarcos.veterinaria_backend.dto.*;
import cl.veterinariasanmarcos.veterinaria_backend.model.*;
import cl.veterinariasanmarcos.veterinaria_backend.repository.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CompraServiceTest {

    @Mock
    private CompraRepository compras;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private ProductoRepository productos;

    private Producto simularProducto(long id, String precio, int stock) {
        Producto p = new Producto();
        p.setId(id);
        p.setNombre("Producto " + id);
        p.setPrecio(new BigDecimal(precio));
        p.setStock(stock);
        when(productos.buscarParaCompra(id)).thenReturn(Optional.of(p));
        return p;
    }

    @InjectMocks
    private CompraService compraService;

    private void simularUsuarioActivo() {
        Usuario usuario = Usuario.builder()
            .activo(true)
            .build();

        when(usuarios.findById(1L))
            .thenReturn(Optional.of(usuario));
    }

    private void simularGuardado() {
        when(compras.save(any(Compra.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private CompraRequest solicitudValida() {
        return new CompraRequest(List.of(
            new CompraRequest.Detalle(
                "3",
                "Metrobay 250mg",
                2,
                new BigDecimal("3900.00")
            )
        ));
    }

    @Test
    void debeRegistrarCompraCorrectamente() {
        simularUsuarioActivo();
        simularGuardado();
        simularProducto(3L, "3900.00", 20);

        var respuesta = compraService.registrar(
            1L, solicitudValida()
        );

        assertNotNull(respuesta);
        assertEquals(1, respuesta.detalles().size());

        verify(compras, times(1))
            .save(any(Compra.class));
    }

    @Test
    void debeCalcularSubtotalCorrectamente() {
        simularUsuarioActivo();
        simularGuardado();
        simularProducto(3L, "3900.00", 20);

        var respuesta = compraService.registrar(
            1L, solicitudValida()
        );

        assertEquals(
            new BigDecimal("7800.00"),
            respuesta.detalles().get(0).subtotal()
        );
    }

    @Test
    void debeCalcularTotalDeVariosProductos() {
        simularUsuarioActivo();
        simularGuardado();
        simularProducto(3L, "3900.00", 20);

        simularProducto(4L, "2000.00", 20);
        var solicitud = new CompraRequest(List.of(
            new CompraRequest.Detalle(
                "3", "Metrobay", 2,
                new BigDecimal("3900.00")
            ),
            new CompraRequest.Detalle(
                "4", "Alimento", 3,
                new BigDecimal("2000.00")
            )
        ));

        var respuesta = compraService.registrar(
            1L, solicitud
        );

        assertEquals(
            new BigDecimal("13800.00"),
            respuesta.total()
        );
    }

    @Test
    void debeAceptarIdentificadorNumerico() {
        simularUsuarioActivo();
        simularGuardado();
        simularProducto(3L, "3900.00", 20);

        var respuesta = compraService.registrar(
            1L, solicitudValida()
        );

        assertEquals(
            "3",
            respuesta.detalles().get(0).productoId()
        );
    }

    @Test
    void debeRegistrarCompraComoPendiente() {
        simularUsuarioActivo();
        simularGuardado();
        simularProducto(3L, "3900.00", 20);

        var respuesta = compraService.registrar(
            1L, solicitudValida()
        );

        assertEquals("PENDIENTE", respuesta.estado());
    }

    @Test
    void debeRechazarProductosDuplicados() {
        simularUsuarioActivo();

        var solicitud = new CompraRequest(List.of(
            new CompraRequest.Detalle(
                "3", "Metrobay", 1,
                new BigDecimal("3900.00")
            ),
            new CompraRequest.Detalle(
                "03", "Metrobay", 2,
                new BigDecimal("3900.00")
            )
        ));

        var error = assertThrows(
            ApplicationException.class,
            () -> compraService.registrar(1L, solicitud)
        );

        assertEquals(
            ApplicationException.Type.INVALID_INPUT,
            error.getType()
        );

        verify(compras, never())
            .save(any(Compra.class));
    }

    @Test
    void debeRechazarUsuarioInexistente() {
        when(usuarios.findById(1L))
            .thenReturn(Optional.empty());

        var error = assertThrows(
            ApplicationException.class,
            () -> compraService.registrar(
                1L, solicitudValida()
            )
        );

        assertEquals(
            ApplicationException.Type.UNAUTHENTICATED,
            error.getType()
        );

        verify(compras, never())
            .save(any(Compra.class));
    }

    @Test
    void debeRechazarUsuarioInactivo() {
        Usuario usuario = Usuario.builder()
            .activo(false)
            .build();

        when(usuarios.findById(1L))
            .thenReturn(Optional.of(usuario));

        var error = assertThrows(
            ApplicationException.class,
            () -> compraService.registrar(
                1L, solicitudValida()
            )
        );

        assertEquals(
            ApplicationException.Type.UNAUTHENTICATED,
            error.getType()
        );

        verify(compras, never())
            .save(any(Compra.class));
    }
    @Test
    void debeUsarPrecioOficialYDescontarStock() {
        simularUsuarioActivo();
        simularGuardado();
        Producto p = simularProducto(3L, "5000.00", 5);
        var respuesta = compraService.registrar(1L, solicitudValida());
        assertEquals(new BigDecimal("10000.00"), respuesta.total());
        assertEquals(3, p.getStock());
    }

    @Test
    void debeRechazarStockInsuficiente() {
        simularUsuarioActivo();
        Producto p = simularProducto(3L, "3900.00", 1);
        var error = assertThrows(ApplicationException.class,
            () -> compraService.registrar(1L, solicitudValida()));
        assertEquals(ApplicationException.Type.CONFLICT, error.getType());
        assertEquals(1, p.getStock());
        verify(compras, never()).save(any());
    }
    @Test
    void reintentoNoDescuentaStockOtraVez() {
        var clave = java.util.UUID.randomUUID();
        var solicitud = new CompraRequest(solicitudValida().detalles(), MedioPago.EFECTIVO, clave);
        when(usuarios.bloquearParaCompra(1L)).thenReturn(Optional.of(Usuario.builder().activo(true).build()));
        Producto p = simularProducto(3L, "3900.00", 20);
        Compra[] guardada = new Compra[1];
        when(compras.findByUsuarioIdAndClaveSolicitud(1L, clave.toString()))
            .thenAnswer(inv -> Optional.ofNullable(guardada[0]));
        when(compras.save(any(Compra.class))).thenAnswer(inv -> {
            guardada[0] = inv.getArgument(0);
            guardada[0].setId(99L);
            return guardada[0];
        });
        assertEquals(99L, compraService.registrar(1L, solicitud).id());
        assertEquals(99L, compraService.registrar(1L, solicitud).id());
        assertEquals(18, p.getStock());
        verify(compras, times(1)).save(any());
        var distinta = new CompraRequest(solicitud.detalles(), MedioPago.TARJETA_SIMULADA, clave);
        assertEquals(ApplicationException.Type.CONFLICT,
            assertThrows(ApplicationException.class, () -> compraService.registrar(1L, distinta)).getType());
    }
}
