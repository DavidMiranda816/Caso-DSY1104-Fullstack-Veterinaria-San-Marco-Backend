package cl.veterinariasanmarcos.veterinaria_backend.config;

import org.springframework.scheduling.annotation.EnableScheduling;
import java.time.Duration;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableScheduling
@ConditionalOnProperty(
    name = "mercado-pago.enabled",
    havingValue = "true"
)
public class MercadoPagoConfig {

    @Bean("mercadoPagoRestClient")
    public RestClient mercadoPagoRestClient(
            @Value("${MERCADO_PAGO_ACCESS_TOKEN:}") String token,
            @Value("${MERCADO_PAGO_TEST_USER_ID:}") String usuarioEsperado) {

        if (token.isBlank()) {
            throw new IllegalStateException(
                "Falta configurar el Access Token de Mercado Pago"
            );
        }

        if (!usuarioEsperado.matches("[0-9]+")) {
            throw new IllegalStateException(
                "Falta configurar el usuario de prueba de Mercado Pago"
            );
        }

        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(15));

        RestClient cliente = RestClient.builder()
            .baseUrl("https://api.mercadopago.com")
            .requestFactory(factory)
            .defaultHeaders(headers -> {
                headers.setBearerAuth(token);
                headers.setContentType(MediaType.APPLICATION_JSON);
                headers.setAccept(
                    java.util.List.of(MediaType.APPLICATION_JSON)
                );
            })
            .build();

        Map<?, ?> identidad;

        try {
            identidad = cliente.get()
                .uri("/users/me")
                .retrieve()
                .body(Map.class);
        } catch (org.springframework.web.client.RestClientException ex) {
            throw new IllegalStateException(
                "No fue posible verificar la cuenta de Mercado Pago"
            );
        }

        if (identidad == null
                || !usuarioEsperado.equals(
                    String.valueOf(identidad.get("id")))
                || !"CL".equals(identidad.get("country_id"))) {

            throw new IllegalStateException(
                "La cuenta de Mercado Pago no coincide con la autorizada"
            );
        }

        return cliente;
    }
}
