package cl.veterinariasanmarcos.veterinaria_backend.controller;

import cl.veterinariasanmarcos.veterinaria_backend.dto.CompraRequest;
import cl.veterinariasanmarcos.veterinaria_backend.services.MercadoPagoService;

import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import cl.veterinariasanmarcos.veterinaria_backend.exception.MercadoPagoException;
import lombok.RequiredArgsConstructor;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/compras/mercado-pago")
@RequiredArgsConstructor
@ConditionalOnProperty(
    name = "mercado-pago.enabled",
    havingValue = "true"
)
public class MercadoPagoController {

    private final MercadoPagoService mercadoPago;

    @ExceptionHandler(MercadoPagoException.class)
    public ResponseEntity<Map<String, String>> manejarErrorPago(
            MercadoPagoException ex) {

        HttpStatus status = switch (ex.getType()) {
            case INVALID_INPUT -> HttpStatus.BAD_REQUEST;
            case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT -> HttpStatus.CONFLICT;
        };

        return ResponseEntity.status(status).body(Map.of(
            "codigo", ex.getCodigo(),
            "mensaje", ex.getMessage()
        ));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MercadoPagoService.OrdenResponse crearOrden(
            Authentication auth,
            @Valid @RequestBody CompraRequest request) {

        return mercadoPago.crearOrden(
            Long.valueOf(auth.getName()),
            request
        );
    }

    @GetMapping("/{compraId}")
    public MercadoPagoService.EstadoResponse consultarEstado(
            Authentication auth,
            @PathVariable Long compraId) {

        return mercadoPago.consultarEstado(
            Long.valueOf(auth.getName()),
            compraId
        );
    }

    @PostMapping("/{compraId}/cancelar")
    public MercadoPagoService.EstadoResponse cancelar(
            Authentication auth,
            @PathVariable Long compraId) {

        return mercadoPago.cancelar(
            Long.valueOf(auth.getName()),
            compraId
        );
    }
}
