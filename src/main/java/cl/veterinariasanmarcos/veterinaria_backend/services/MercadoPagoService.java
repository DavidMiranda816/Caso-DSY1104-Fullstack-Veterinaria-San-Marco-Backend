package cl.veterinariasanmarcos.veterinaria_backend.services;

import cl.veterinariasanmarcos.veterinaria_backend.dto.CompraRequest;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;
import cl.veterinariasanmarcos.veterinaria_backend.exception.MercadoPagoException;
import cl.veterinariasanmarcos.veterinaria_backend.integration.MercadoPagoClient;
import cl.veterinariasanmarcos.veterinaria_backend.integration.MercadoPagoRespuesta;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.client.RestClientException;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(
    name = "mercado-pago.enabled",
    havingValue = "true"
)
public class MercadoPagoService {

    private final MercadoPagoPersistenciaService persistencia;
    private final MercadoPagoClient cliente;

    public record OrdenResponse(
        Long compraId,
        String ordenId,
        String checkoutUrl,
        String estado
    ) {}

    public OrdenResponse crearOrden(
            Long usuarioId,
            CompraRequest request) {

        MercadoPagoPersistenciaService.Reserva reserva;

        try {
            reserva = persistencia.preparar(usuarioId, request);
        } catch (ApplicationException ex) {
            String mensaje = ex.getMessage();

            boolean rechazo =
                ex.getType() == ApplicationException.Type.INVALID_INPUT
                || (ex.getType() == ApplicationException.Type.NOT_FOUND
                    && "Producto no disponible".equals(mensaje))
                || (ex.getType() == ApplicationException.Type.CONFLICT
                    && mensaje != null
                    && mensaje.startsWith("Stock insuficiente:"));

            if (rechazo) {
                throw new MercadoPagoException(
                    ex.getType(),
                    "RESERVA_RECHAZADA",
                    mensaje
                );
            }

            throw ex;
        }

        if ("CREADA".equals(reserva.estado())
                && reserva.ordenMpId() != null
                && reserva.checkoutUrl() != null) {

            return new OrdenResponse(
                reserva.compra().id(),
                reserva.ordenMpId(),
                reserva.checkoutUrl(),
                reserva.estado()
            );
        }

        if (!"CREANDO".equals(reserva.estado())
                || reserva.ordenMpId() != null) {

            throw new ApplicationException(
                ApplicationException.Type.CONFLICT,
                "La compra no admite una nueva orden"
            );
        }

        MercadoPagoRespuesta orden;

        try {
            var datos = cliente.crearOrden(
                reserva.solicitudJson(),
                reserva.claveIdempotencia()
            );

            orden = MercadoPagoRespuesta.validarCreacion(
                datos,
                reserva.referenciaExterna(),
                reserva.compra().total()
            );

        } catch (RestClientException
                | IllegalStateException
                | IllegalArgumentException ex) {

            throw new MercadoPagoException(
                ApplicationException.Type.CONFLICT,
                "ORDEN_NO_CONFIRMADA",
                "No fue posible confirmar la orden. "
                + "Reintente la misma compra."
            );
        }

        persistencia.guardarOrden(
            reserva.compra().id(),
            orden.ordenId(),
            orden.checkoutUrl()
        );

        return new OrdenResponse(
            reserva.compra().id(),
            orden.ordenId(),
            orden.checkoutUrl(),
            "CREADA"
        );
    }

    public record EstadoResponse(
        Long compraId,
        String estado,
        String estadoPago
    ) {}

    public EstadoResponse consultarEstado(
            Long usuarioId,
            Long compraId) {

        var consulta = persistencia.consultar(
            usuarioId, compraId
        );

        if (consulta.ordenId() != null
                && "CREADA".equals(consulta.estado())) {

            cl.veterinariasanmarcos.veterinaria_backend.integration.MercadoPagoEstado remoto;

            try {
                remoto = cl.veterinariasanmarcos.veterinaria_backend.integration.MercadoPagoEstado.validar(
                    cliente.consultarOrden(consulta.ordenId()),
                    consulta.ordenId(),
                    consulta.referenciaExterna(),
                    consulta.total()
                );

            } catch (RestClientException
                    | IllegalStateException
                    | IllegalArgumentException ex) {

                throw new ApplicationException(
                    ApplicationException.Type.CONFLICT,
                    "No fue posible verificar el pago"
                );
            }

            persistencia.actualizarEstado(
                usuarioId,
                compraId,
                consulta.ordenId(),
                remoto
            );
        }

        var actual = persistencia.consultar(
            usuarioId, compraId
        );

        return new EstadoResponse(
            actual.compraId(),
            actual.estado(),
            actual.estadoPago()
        );
    }

    public EstadoResponse cancelar(
            Long usuarioId,
            Long compraId) {

        var actual = consultarEstado(usuarioId, compraId);

        if ("CANCELADA".equals(actual.estado())) {
            return actual;
        }

        var consulta = persistencia.consultar(
            usuarioId, compraId
        );

        if (!"CREADA".equals(consulta.estado())
                || consulta.ordenId() == null) {

            throw new ApplicationException(
                ApplicationException.Type.CONFLICT,
                "La compra no admite cancelacion"
            );
        }

        String clave = java.util.UUID.nameUUIDFromBytes(
            ("cancelar:" + consulta.ordenId())
                .getBytes(java.nio.charset.StandardCharsets.UTF_8)
        ).toString();

        try {
            cliente.cancelarOrden(
                consulta.ordenId(), clave
            );

        } catch (RestClientException ex) {

            var reconciliado = consultarEstado(
                usuarioId, compraId
            );

            if ("CANCELADA".equals(reconciliado.estado())
                    || "PAGADA".equals(reconciliado.estado())) {
                return reconciliado;
            }

            throw new ApplicationException(
                ApplicationException.Type.CONFLICT,
                "No fue posible confirmar la cancelacion"
            );
        }

        return consultarEstado(usuarioId, compraId);
    }
}
