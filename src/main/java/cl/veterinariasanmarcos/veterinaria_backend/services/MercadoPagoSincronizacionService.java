package cl.veterinariasanmarcos.veterinaria_backend.services;

import cl.veterinariasanmarcos.veterinaria_backend.repository.PagoMercadoPagoRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(
    name = {
        "mercado-pago.enabled",
        "mercado-pago.sincronizacion.enabled"
    },
    havingValue = "true"
)
public class MercadoPagoSincronizacionService {

    private final PagoMercadoPagoRepository pagos;
    private final MercadoPagoService mercadoPago;

    private int pagina = 0;

    @Scheduled(
        fixedDelayString =
            "${mercado-pago.sincronizacion.intervalo-ms:60000}",
        initialDelayString =
            "${mercado-pago.sincronizacion.inicio-ms:30000}"
    )
    public void sincronizarPendientes() {

        var pendientes = pagos.buscarPendientes(
            PageRequest.of(pagina, 20)
        );

        if (pendientes.isEmpty()) {
            pagina = 0;
            return;
        }

        for (Object[] pendiente : pendientes) {

            Long compraId = (Long) pendiente[0];
            Long usuarioId = (Long) pendiente[1];

            try {
                var resultado = mercadoPago.consultarEstado(
                    usuarioId, compraId
                );

                log.info(
                    "Mercado Pago: compra={}, estado={}",
                    compraId,
                    resultado.estado()
                );

            } catch (RuntimeException ex) {

                log.warn(
                    "No se pudo sincronizar la compra {}: {}",
                    compraId,
                    ex.getClass().getSimpleName()
                );
            }
        }

        pagina = pendientes.size() < 20
            ? 0
            : pagina + 1;
    }
}
