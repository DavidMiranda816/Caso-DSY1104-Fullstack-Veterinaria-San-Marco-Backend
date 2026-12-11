package cl.veterinariasanmarcos.veterinaria_backend.services;

import cl.veterinariasanmarcos.veterinaria_backend.dto.*;
import cl.veterinariasanmarcos.veterinaria_backend.model.*;
import cl.veterinariasanmarcos.veterinaria_backend.repository.*;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.util.UUID;
import tools.jackson.databind.json.JsonMapper;
import cl.veterinariasanmarcos.veterinaria_backend.integration.MercadoPagoSolicitud;

@Service
@RequiredArgsConstructor
public class MercadoPagoPersistenciaService {

    private final CompraService compraService;
    private final CompraRepository compras;
    private final PagoMercadoPagoRepository pagos;
    private final ProductoRepository productos;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public record Reserva(
        CompraResponse compra,
        String claveIdempotencia,
        String referenciaExterna,
        String ordenMpId,
        String checkoutUrl,
        String estado,
        String solicitudJson
    ) {}

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Reserva preparar(
            Long usuarioId, CompraRequest request) {

        CompraResponse respuesta =
            compraService.reservarParaMercadoPago(
                usuarioId, request
            );

        Compra compra = compras
            .findByIdAndUsuarioId(respuesta.id(), usuarioId)
            .orElseThrow(() -> new ApplicationException(
                ApplicationException.Type.NOT_FOUND,
                "Compra no disponible"
            ));

        PagoMercadoPago pago = pagos
            .findByCompraId(compra.getId())
            .orElseGet(() -> {
                PagoMercadoPago nuevo = new PagoMercadoPago();
                nuevo.setCompra(compra);
                nuevo.setClaveIdempotencia(
                    UUID.randomUUID().toString()
                );
                nuevo.setReferenciaExterna(
                    "VSM-" + UUID.randomUUID()
                );
                nuevo.setSolicitudJson(
                    jsonMapper.writeValueAsString(
                        MercadoPagoSolicitud.crear(
                            respuesta,
                            nuevo.getReferenciaExterna(),
                            compra.getUsuario().getCorreo()
                        )
                    )
                );

                return pagos.save(nuevo);
            });

        return new Reserva(
            respuesta,
            pago.getClaveIdempotencia(),
            pago.getReferenciaExterna(),
            pago.getOrdenMpId(),
            pago.getCheckoutUrl(),
            pago.getEstado(),
            pago.getSolicitudJson()
        );
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void guardarOrden(
            Long compraId,
            String ordenId,
            String checkoutUrl) {

        PagoMercadoPago pago = pagos
            .bloquearPorCompraId(compraId)
            .orElseThrow(() -> new ApplicationException(
                ApplicationException.Type.NOT_FOUND,
                "Pago no disponible"
            ));

        if (pago.getOrdenMpId() != null) {
            if (!pago.getOrdenMpId().equals(ordenId)) {
                throw new ApplicationException(
                    ApplicationException.Type.CONFLICT,
                    "La compra ya tiene otra orden"
                );
            }
            return;
        }

        if (!"CREANDO".equals(pago.getEstado())
                || pago.isStockLiberado()) {
            throw new ApplicationException(
                ApplicationException.Type.CONFLICT,
                "El pago no admite esta operacion"
            );
        }

        pago.setOrdenMpId(ordenId);
        pago.setCheckoutUrl(checkoutUrl);
        pago.setEstado("CREADA");
        pago.setFechaActualizacion(
            java.time.LocalDateTime.now()
        );

        pagos.save(pago);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void actualizarEstado(
            Long usuarioId,
            Long compraId,
            String ordenId,
            cl.veterinariasanmarcos.veterinaria_backend.integration.MercadoPagoEstado remoto) {

        PagoMercadoPago pago = pagos
            .bloquearPorCompraId(compraId)
            .orElseThrow(() -> new ApplicationException(
                ApplicationException.Type.NOT_FOUND,
                "Pago no disponible"
            ));

        Compra compra = pago.getCompra();

        if (!usuarioId.equals(compra.getUsuario().getId())) {
            throw new ApplicationException(
                ApplicationException.Type.NOT_FOUND,
                "Pago no disponible"
            );
        }

        if (ordenId == null
                || !ordenId.equals(pago.getOrdenMpId())) {
            throw new ApplicationException(
                ApplicationException.Type.CONFLICT,
                "Orden incorrecta"
            );
        }

        if ("PAGADA".equals(pago.getEstado())
                || "CANCELADA".equals(pago.getEstado())
                || pago.isStockLiberado()) {
            return;
        }

        if (!"CREADA".equals(pago.getEstado())) {
            return;
        }

        if (remoto.acreditado(compra.getTotal())) {

            pago.setEstado("PAGADA");
            compra.setEstadoPago("PAGADO");

        } else if (remoto.canceladoSinPago()) {

            liberarStock(compra);

            pago.setStockLiberado(true);
            pago.setEstado("CANCELADA");
            compra.setEstadoPago("CANCELADO");
            compra.setEstado("CANCELADO");

        } else {
            return;
        }

        pago.setFechaActualizacion(
            java.time.LocalDateTime.now()
        );

        compras.save(compra);
        pagos.save(pago);
    }

    private void liberarStock(Compra compra) {

        var cantidades = new java.util.TreeMap<Long, Integer>();

        for (DetalleCompra detalle : compra.getDetalles()) {

            cantidades.merge(
                Long.valueOf(detalle.getProductoId()),
                detalle.getCantidad(),
                Math::addExact
            );
        }

        for (var entrada : cantidades.entrySet()) {

            Producto producto = productos
                .buscarParaCompra(entrada.getKey())
                .orElseThrow(() -> new ApplicationException(
                    ApplicationException.Type.CONFLICT,
                    "No se pudo recuperar el inventario"
                ));

            producto.setStock(
                Math.addExact(
                    producto.getStock(),
                    entrada.getValue()
                )
            );

            productos.save(producto);
        }
    }

    public record Consulta(
        Long compraId,
        String ordenId,
        String referenciaExterna,
        java.math.BigDecimal total,
        String estado,
        String estadoPago
    ) {}

    @Transactional(readOnly = true)
    public Consulta consultar(
            Long usuarioId,
            Long compraId) {

        Compra compra = compras
            .findByIdAndUsuarioId(compraId, usuarioId)
            .orElseThrow(() -> new ApplicationException(
                ApplicationException.Type.NOT_FOUND,
                "Compra no disponible"
            ));

        PagoMercadoPago pago = pagos
            .findByCompraId(compraId)
            .orElseThrow(() -> new ApplicationException(
                ApplicationException.Type.NOT_FOUND,
                "Pago no disponible"
            ));

        return new Consulta(
            compra.getId(),
            pago.getOrdenMpId(),
            pago.getReferenciaExterna(),
            compra.getTotal(),
            pago.getEstado(),
            compra.getEstadoPago()
        );
    }
}
