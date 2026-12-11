package cl.veterinariasanmarcos.veterinaria_backend.services;

import cl.veterinariasanmarcos.veterinaria_backend.dto.*;
import cl.veterinariasanmarcos.veterinaria_backend.model.*;
import cl.veterinariasanmarcos.veterinaria_backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;

@Service
@RequiredArgsConstructor
public class CompraService {

    private final CompraRepository compras;
    private final UsuarioRepository usuarios;
    private final ProductoRepository productos;

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public CompraResponse registrar(Long usuarioId, CompraRequest request) {

        if (request.medioPago() == MedioPago.MERCADO_PAGO) {
            throw new ApplicationException(
                ApplicationException.Type.INVALID_INPUT,
                "Mercado Pago requiere su propio flujo de pago"
            );
        }


        return registrarInternamente(usuarioId, request);
    }

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public CompraResponse reservarParaMercadoPago(
            Long usuarioId, CompraRequest request) {

        if (request.medioPago() != MedioPago.MERCADO_PAGO
                || request.claveSolicitud() == null) {
            throw new ApplicationException(
                ApplicationException.Type.INVALID_INPUT,
                "Mercado Pago requiere una clave de solicitud"
            );
        }

        return registrarInternamente(usuarioId, request);
    }

    private CompraResponse registrarInternamente(
            Long usuarioId, CompraRequest request) {

        Usuario usuario = (request.claveSolicitud() == null ? usuarios.findById(usuarioId) : usuarios.bloquearParaCompra(usuarioId))
            .filter(u -> Boolean.TRUE.equals(u.getActivo()))
            .orElseThrow(() -> new ApplicationException(
                ApplicationException.Type.UNAUTHENTICATED, "Usuario no disponible"
            ));

        Compra compra = new Compra();
        compra.setUsuario(usuario);
        compra.setMedioPago(request.medioPago() == null ? MedioPago.EFECTIVO : request.medioPago());
        compra.setEstadoPago(compra.getMedioPago() == MedioPago.TARJETA_SIMULADA ? "SIMULADO" : "PENDIENTE");
        compra.setFecha(LocalDateTime.now());
        compra.setEstado("PENDIENTE");

        BigDecimal total = BigDecimal.ZERO;
        var items = new TreeMap<Long, CompraRequest.Detalle>();
        for (var item : request.detalles()) {
            Long id;
            try {
                id = Long.valueOf(item.productoId());
                if (id <= 0) throw new NumberFormatException();
            } catch (NumberFormatException ex) {
                throw new ApplicationException(ApplicationException.Type.INVALID_INPUT, "Identificador de producto inválido");
            }
            if (item.cantidad() == null || item.cantidad() < 1 || item.cantidad() > 1000 || items.putIfAbsent(id, item) != null) {
                throw new ApplicationException(ApplicationException.Type.INVALID_INPUT, "Cantidad inválida o producto duplicado");
            }
        }

        if (request.claveSolicitud() != null) {
            String clave = request.claveSolicitud().toString();
            var anterior = compras.findByUsuarioIdAndClaveSolicitud(usuarioId, clave);
            if (anterior.isPresent()) {
                Compra existente = anterior.get();
                boolean coincide = existente.getMedioPago() == compra.getMedioPago()
                    && existente.getDetalles().size() == items.size()
                    && existente.getDetalles().stream().allMatch(detalle -> {
                        var solicitado = items.get(Long.valueOf(detalle.getProductoId()));
                        return solicitado != null && solicitado.cantidad().equals(detalle.getCantidad());
                    });
                if (!coincide) throw new ApplicationException(ApplicationException.Type.CONFLICT,
                    "La clave de solicitud ya corresponde a otra compra");
                return respuesta(existente);
            }
            compra.setClaveSolicitud(clave);
        }

        for (var entrada : items.entrySet()) {
            var item = entrada.getValue();
            Producto producto = productos.buscarParaCompra(entrada.getKey())
                .orElseThrow(() -> new ApplicationException(ApplicationException.Type.NOT_FOUND, "Producto no disponible"));
            if (producto.getStock() < item.cantidad()) {
                throw new ApplicationException(ApplicationException.Type.CONFLICT, "Stock insuficiente: " + producto.getNombre());
            }
            producto.setStock(producto.getStock() - item.cantidad());
            DetalleCompra detalle = new DetalleCompra();
            detalle.setProductoId(producto.getId().toString());
            detalle.setNombre(producto.getNombre());
            detalle.setCantidad(item.cantidad());
            detalle.setPrecioUnitario(producto.getPrecio());
            detalle.setSubtotal(producto.getPrecio().multiply(BigDecimal.valueOf(item.cantidad())));

            total = total.add(detalle.getSubtotal());
            compra.agregar(detalle);
        }

        compra.setTotal(total);
        compra.setPreciosVerificados(true);

        Compra guardada = compras.save(compra);

        return respuesta(guardada);
    }

    @Transactional(readOnly = true)
    public java.util.List<CompraResponse> historial(Long usuarioId) {
        return compras.findByUsuarioIdOrderByFechaDescIdDesc(usuarioId).stream().map(this::respuesta).toList();
    }

    @Transactional(readOnly = true)
    public CompraResponse detalle(Long usuarioId, Long compraId) {
        return respuesta(compras.findByIdAndUsuarioId(compraId, usuarioId)
            .orElseThrow(() -> new ApplicationException(ApplicationException.Type.NOT_FOUND, "Compra no disponible")));
    }

    @Transactional(readOnly = true)
    public java.util.List<CompraResponse> listarAdministrativas() {
        return compras.findAllByOrderByFechaDescIdDesc().stream().map(this::respuesta).toList();
    }
    @Transactional(readOnly = true)
    public CompraResponse detalleAdministrativo(Long id) {
        return respuesta(compras.findById(id).orElseThrow(() ->
            new ApplicationException(ApplicationException.Type.NOT_FOUND, "Compra no disponible")));
    }
    private CompraResponse respuesta(Compra guardada) {
        return new CompraResponse(
            guardada.getId(),
            guardada.getFecha(),
            guardada.getEstado(),
            guardada.getTotal(),
            guardada.isPreciosVerificados(),
            guardada.getDetalles().stream()
                .map(d -> new CompraResponse.Detalle(
                    d.getProductoId(),
                    d.getNombre(),
                    d.getCantidad(),
                    d.getPrecioUnitario(),
                    d.getSubtotal()
                ))
                .toList(),
            guardada.getMedioPago() == null ? null : guardada.getMedioPago().name(),
            guardada.getEstadoPago()
        );
    }
}
