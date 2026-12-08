package cl.veterinariasanmarcos.veterinaria_backend.services;

import cl.veterinariasanmarcos.veterinaria_backend.dto.*;
import cl.veterinariasanmarcos.veterinaria_backend.model.*;
import cl.veterinariasanmarcos.veterinaria_backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;

@Service
@RequiredArgsConstructor
public class CompraService {

    private final CompraRepository compras;
    private final UsuarioRepository usuarios;

    @Transactional
    public CompraResponse registrar(Long usuarioId, CompraRequest request) {

        Usuario usuario = usuarios.findById(usuarioId)
            .filter(u -> Boolean.TRUE.equals(u.getActivo()))
            .orElseThrow(() -> new ApplicationException(
                ApplicationException.Type.UNAUTHENTICATED, "Usuario no disponible"
            ));

        Compra compra = new Compra();
        compra.setUsuario(usuario);
        compra.setFecha(LocalDateTime.now());
        compra.setEstado("PENDIENTE");

        BigDecimal total = BigDecimal.ZERO;
        var ids = new HashSet<String>();

        for (var item : request.detalles()) {

            if (!ids.add(item.productoId().toUpperCase(Locale.ROOT))) {
                throw new ApplicationException(
                    ApplicationException.Type.INVALID_INPUT, "Producto duplicado"
                );
            }

            DetalleCompra detalle = new DetalleCompra();

            detalle.setProductoId(item.productoId());
            detalle.setNombre(item.nombre());
            detalle.setCantidad(item.cantidad());

            // Precio declarado por el cliente, aun no verificado.
            detalle.setPrecioUnitario(item.precioUnitario());

            detalle.setSubtotal(
                item.precioUnitario()
                    .multiply(BigDecimal.valueOf(item.cantidad()))
            );

            total = total.add(detalle.getSubtotal());
            compra.agregar(detalle);
        }

        compra.setTotal(total);

        Compra guardada = compras.save(compra);

        return new CompraResponse(
            guardada.getId(),
            guardada.getFecha(),
            guardada.getEstado(),
            guardada.getTotal(),
            false,
            guardada.getDetalles().stream()
                .map(d -> new CompraResponse.Detalle(
                    d.getProductoId(),
                    d.getNombre(),
                    d.getCantidad(),
                    d.getPrecioUnitario(),
                    d.getSubtotal()
                ))
                .toList()
        );
    }
}
