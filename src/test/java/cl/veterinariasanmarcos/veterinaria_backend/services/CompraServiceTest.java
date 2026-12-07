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
                "ME003",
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

        var solicitud = new CompraRequest(List.of(
            new CompraRequest.Detalle(
                "ME003", "Metrobay", 2,
                new BigDecimal("3900.00")
            ),
            new CompraRequest.Detalle(
                "AL001", "Alimento", 3,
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
    void debeAceptarIdentificadorAlfanumerico() {
        simularUsuarioActivo();
        simularGuardado();

        var respuesta = compraService.registrar(
            1L, solicitudValida()
        );

        assertEquals(
            "ME003",
            respuesta.detalles().get(0).productoId()
        );
    }

    @Test
    void debeRegistrarCompraComoPendiente() {
        simularUsuarioActivo();
        simularGuardado();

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
                "ME003", "Metrobay", 1,
                new BigDecimal("3900.00")
            ),
            new CompraRequest.Detalle(
                "me003", "Metrobay", 2,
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
}
