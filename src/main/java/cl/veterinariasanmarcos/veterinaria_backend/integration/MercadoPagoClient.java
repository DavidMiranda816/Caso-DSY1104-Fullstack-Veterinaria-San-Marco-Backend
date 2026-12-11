package cl.veterinariasanmarcos.veterinaria_backend.integration;

import java.util.Map;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@ConditionalOnProperty(
    name = "mercado-pago.enabled",
    havingValue = "true"
)
public class MercadoPagoClient {

    private final RestClient cliente;

    public MercadoPagoClient(
            @Qualifier("mercadoPagoRestClient")
            RestClient cliente) {
        this.cliente = cliente;
    }

    public Map<?, ?> crearOrden(
            String solicitud,
            String claveIdempotencia) {

        return cliente.post()
            .uri("/v1/orders")
            .header("X-Idempotency-Key", claveIdempotencia)
            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
            .body(solicitud)
            .retrieve()
            .body(Map.class);
    }

    public Map<?, ?> consultarOrden(String ordenId) {

        return cliente.get()
            .uri("/v1/orders/{id}", ordenId)
            .retrieve()
            .body(Map.class);
    }

    public void cancelarOrden(
            String ordenId,
            String claveIdempotencia) {

        cliente.post()
            .uri("/v1/orders/{id}/cancel", ordenId)
            .header("X-Idempotency-Key", claveIdempotencia)
            .retrieve()
            .toBodilessEntity();
    }
}
