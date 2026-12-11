package cl.veterinariasanmarcos.veterinaria_backend.services;

import cl.veterinariasanmarcos.veterinaria_backend.repository.PagoMercadoPagoRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.mockito.Mockito.*;

class MercadoPagoSincronizacionServiceTest {

    private PagoMercadoPagoRepository pagos;
    private MercadoPagoService mercadoPago;
    private MercadoPagoSincronizacionService servicio;

    @BeforeEach
    void preparar() {
        pagos = mock(PagoMercadoPagoRepository.class);
        mercadoPago = mock(MercadoPagoService.class);

        servicio = new MercadoPagoSincronizacionService(
            pagos, mercadoPago
        );
    }

    @Test
    void noConsultaCuandoNoHayPendientes() {

        when(pagos.buscarPendientes(PageRequest.of(0, 20)))
            .thenReturn(List.of());

        servicio.sincronizarPendientes();

        verifyNoInteractions(mercadoPago);
    }

    @Test
    void sincronizaCompraPendiente() {

        when(pagos.buscarPendientes(PageRequest.of(0, 20)))
            .thenReturn(List.<Object[]>of(
                new Object[]{2L, 1L}
            ));

        when(mercadoPago.consultarEstado(1L, 2L))
            .thenReturn(
                new MercadoPagoService.EstadoResponse(
                    2L, "PAGADA", "PAGADO"
                )
            );

        servicio.sincronizarPendientes();

        verify(mercadoPago).consultarEstado(1L, 2L);
    }

    @Test
    void continuaSiUnaCompraFalla() {

        when(pagos.buscarPendientes(PageRequest.of(0, 20)))
            .thenReturn(List.of(
                new Object[]{2L, 1L},
                new Object[]{3L, 1L}
            ));

        when(mercadoPago.consultarEstado(1L, 2L))
            .thenThrow(new IllegalStateException());

        when(mercadoPago.consultarEstado(1L, 3L))
            .thenReturn(
                new MercadoPagoService.EstadoResponse(
                    3L, "PAGADA", "PAGADO"
                )
            );

        servicio.sincronizarPendientes();

        verify(mercadoPago).consultarEstado(1L, 2L);
        verify(mercadoPago).consultarEstado(1L, 3L);
    }

    @Test
    void avanzaPaginaCuandoElLoteEstaCompleto() {

        List<Object[]> lote = new java.util.ArrayList<>();

        for (long id = 1; id <= 20; id++) {
            lote.add(new Object[]{id, 1L});
        }

        when(pagos.buscarPendientes(PageRequest.of(0, 20)))
            .thenReturn(lote);

        when(pagos.buscarPendientes(PageRequest.of(1, 20)))
            .thenReturn(List.of());

        when(mercadoPago.consultarEstado(eq(1L), anyLong()))
            .thenAnswer(invocacion ->
                new MercadoPagoService.EstadoResponse(
                    invocacion.getArgument(1),
                    "CREADA",
                    "PENDIENTE"
                )
            );

        servicio.sincronizarPendientes();
        servicio.sincronizarPendientes();

        verify(pagos).buscarPendientes(PageRequest.of(1, 20));
        verify(mercadoPago, times(20))
            .consultarEstado(eq(1L), anyLong());
    }
}
