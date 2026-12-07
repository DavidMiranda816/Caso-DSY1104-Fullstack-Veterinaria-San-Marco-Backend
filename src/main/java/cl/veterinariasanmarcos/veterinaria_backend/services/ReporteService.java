package cl.veterinariasanmarcos.veterinaria_backend.services;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.veterinariasanmarcos.veterinaria_backend.dto.ReporteAdministrativoResponse;
import cl.veterinariasanmarcos.veterinaria_backend.dto.ReporteAdministrativoResponse.Compras;
import cl.veterinariasanmarcos.veterinaria_backend.dto.ReporteAdministrativoResponse.CompraPorEstado;
import cl.veterinariasanmarcos.veterinaria_backend.dto.ReporteAdministrativoResponse.Inventario;
import cl.veterinariasanmarcos.veterinaria_backend.dto.ReporteAdministrativoResponse.ProductoMasComprado;
import cl.veterinariasanmarcos.veterinaria_backend.dto.ReporteAdministrativoResponse.Solicitudes;
import cl.veterinariasanmarcos.veterinaria_backend.model.Compra;
import cl.veterinariasanmarcos.veterinaria_backend.model.DetalleCompra;
import cl.veterinariasanmarcos.veterinaria_backend.model.Producto;
import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;
import cl.veterinariasanmarcos.veterinaria_backend.repository.CompraRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.ProductoRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.SolicitudRepository;

@Service
@Transactional(readOnly = true)
public class ReporteService {

    private final SolicitudRepository solicitudRepository;
    private final CompraRepository compraRepository;
    private final ProductoRepository productoRepository;
    private final PoliticaStockCritico politicaStockCritico;

    public ReporteService(
            SolicitudRepository solicitudRepository,
            CompraRepository compraRepository,
            ProductoRepository productoRepository,
            PoliticaStockCritico politicaStockCritico) {
        this.solicitudRepository = solicitudRepository;
        this.compraRepository = compraRepository;
        this.productoRepository = productoRepository;
        this.politicaStockCritico = politicaStockCritico;
    }

    public ReporteAdministrativoResponse generar(LocalDate desde, LocalDate hasta) {
        LocalDateTime inicio = desde == null ? null : desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta == null ? null : hasta.plusDays(1).atStartOfDay();
        List<Solicitud> solicitudes = cargarSolicitudes(inicio, finExclusivo);
        List<Compra> compras = cargarCompras(inicio, finExclusivo);
        List<Producto> productos = productoRepository.findAll();

        return new ReporteAdministrativoResponse(
                desde,
                hasta,
                LocalDateTime.now(),
                resumirSolicitudes(solicitudes),
                resumirCompras(compras),
                resumirInventario(productos));
    }

    private List<Solicitud> cargarSolicitudes(LocalDateTime inicio, LocalDateTime finExclusivo) {
        if (inicio != null && finExclusivo != null) {
            return solicitudRepository
                    .findByFechaCreacionGreaterThanEqualAndFechaCreacionLessThan(inicio, finExclusivo);
        }
        if (inicio != null) {
            return solicitudRepository.findByFechaCreacionGreaterThanEqual(inicio);
        }
        if (finExclusivo != null) {
            return solicitudRepository.findByFechaCreacionLessThan(finExclusivo);
        }
        return solicitudRepository.findAllByOrderByFechaHoraAscIdAsc();
    }

    private List<Compra> cargarCompras(LocalDateTime inicio, LocalDateTime finExclusivo) {
        if (inicio != null && finExclusivo != null) {
            return compraRepository.findByFechaGreaterThanEqualAndFechaLessThan(inicio, finExclusivo);
        }
        if (inicio != null) {
            return compraRepository.findByFechaGreaterThanEqual(inicio);
        }
        if (finExclusivo != null) {
            return compraRepository.findByFechaLessThan(finExclusivo);
        }
        return compraRepository.findAll();
    }

    private Solicitudes resumirSolicitudes(List<Solicitud> solicitudes) {
        long pendientes = 0;
        long confirmadas = 0;
        long completadas = 0;
        long canceladas = 0;
        long reprogramadas = 0;

        for (Solicitud solicitud : solicitudes) {
            switch (solicitud.getEstado()) {
                case PENDIENTE -> pendientes++;
                case CONFIRMADA -> confirmadas++;
                case COMPLETADA -> completadas++;
                case CANCELADA -> canceladas++;
                case REPROGRAMADA -> reprogramadas++;
            }
        }
        return new Solicitudes(
                solicitudes.size(),
                pendientes,
                confirmadas,
                completadas,
                canceladas,
                reprogramadas);
    }

    private Compras resumirCompras(List<Compra> compras) {
        BigDecimal montoDeclarado = BigDecimal.ZERO;
        List<CompraPorEstado> porEstado = new ArrayList<>();
        List<ProductoMasComprado> productos = new ArrayList<>();

        for (Compra compra : compras) {
            montoDeclarado = montoDeclarado.add(compra.getTotal());
            int indiceEstado = buscarEstadoCompra(porEstado, compra.getEstado());
            if (indiceEstado == -1) {
                porEstado.add(new CompraPorEstado(compra.getEstado(), 1));
            } else {
                CompraPorEstado estadoActual = porEstado.get(indiceEstado);
                porEstado.set(indiceEstado, new CompraPorEstado(
                        estadoActual.estado(),
                        estadoActual.cantidad() + 1));
            }

            for (DetalleCompra detalle : compra.getDetalles()) {
                int indiceProducto = buscarProducto(productos, detalle.getProductoId());
                if (indiceProducto == -1) {
                    productos.add(new ProductoMasComprado(
                            detalle.getProductoId(),
                            detalle.getNombre(),
                            detalle.getCantidad(),
                            detalle.getSubtotal()));
                } else {
                    ProductoMasComprado productoActual = productos.get(indiceProducto);
                    productos.set(indiceProducto, new ProductoMasComprado(
                            productoActual.productoId(),
                            productoActual.nombre(),
                            productoActual.unidades() + detalle.getCantidad(),
                            productoActual.montoDeclarado().add(detalle.getSubtotal())));
                }
            }
        }

        int maxProductosMasComprados = 5;
        List<ProductoMasComprado> masComprados = productos.stream()
                .sorted(Comparator.comparingLong(ProductoMasComprado::unidades)
                        .reversed()
                        .thenComparing(ProductoMasComprado::productoId))
                .limit(maxProductosMasComprados)
                .toList();

        return new Compras(
                compras.size(),
                montoDeclarado,
                false,
                porEstado,
                masComprados);
    }

    private int buscarEstadoCompra(List<CompraPorEstado> comprasPorEstado, String estado) {
        for (int indice = 0; indice < comprasPorEstado.size(); indice++) {
            if (comprasPorEstado.get(indice).estado().equals(estado)) {
                return indice;
            }
        }
        return -1;
    }

    private int buscarProducto(List<ProductoMasComprado> productos, String productoId) {
        for (int indice = 0; indice < productos.size(); indice++) {
            if (productos.get(indice).productoId().equals(productoId)) {
                return indice;
            }
        }
        return -1;
    }

    private Inventario resumirInventario(List<Producto> productos) {
        long unidades = 0;
        long criticos = 0;
        BigDecimal valorReferencial = BigDecimal.ZERO;
        List<String> categoriasUnicas = new ArrayList<>();

        for (Producto producto : productos) {
            unidades += producto.getStock();
            if (politicaStockCritico.esCritico(producto.getStock())) {
                criticos++;
            }
            if (!categoriasUnicas.contains(producto.getCategoria())) {
                categoriasUnicas.add(producto.getCategoria());
            }
            valorReferencial = valorReferencial.add(
                    producto.getPrecio().multiply(BigDecimal.valueOf(producto.getStock())));
        }
        return new Inventario(
                productos.size(),
                unidades,
                criticos,
                politicaStockCritico.obtenerUmbral(),
                valorReferencial,
                categoriasUnicas.size());
    }
}
