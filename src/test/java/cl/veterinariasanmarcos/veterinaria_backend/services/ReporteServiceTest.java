package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import cl.veterinariasanmarcos.veterinaria_backend.model.Compra;
import cl.veterinariasanmarcos.veterinaria_backend.model.DetalleCompra;
import cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Producto;
import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;
import cl.veterinariasanmarcos.veterinaria_backend.repository.CompraRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.ProductoRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.SolicitudRepository;

@ExtendWith(MockitoExtension.class)
class ReporteServiceTest {

    @Mock
    private SolicitudRepository solicitudRepository;

    @Mock
    private CompraRepository compraRepository;

    @Mock
    private ProductoRepository productoRepository;

    private ReporteService reporteService;

    @BeforeEach
    void setUp() {
        reporteService = new ReporteService(
                solicitudRepository,
                compraRepository,
                productoRepository,
                new PoliticaStockCritico());
    }

    @Test
    void reporteResumeSolicitudesComprasEInventarioActual() {
        when(solicitudRepository.findAllByOrderByFechaHoraAscIdAsc())
                .thenReturn(List.of(
                        solicitud(EstadoSolicitud.PENDIENTE),
                        solicitud(EstadoSolicitud.COMPLETADA),
                        solicitud(EstadoSolicitud.COMPLETADA)));
        when(compraRepository.findAll()).thenReturn(List.of(compra()));
        when(productoRepository.findAll()).thenReturn(List.of(
                producto("Alimento", 15, "1000.00"),
                producto("Alimento", 0, "500.00"),
                producto("Farmacia", 20, "250.00")));

        var reporte = reporteService.generar(null, null);

        assertEquals(3L, reporte.solicitudes().total());
        assertEquals(1L, reporte.solicitudes().pendientes());
        assertEquals(0L, reporte.solicitudes().confirmadas());
        assertEquals(2L, reporte.solicitudes().completadas());
        assertEquals(0L, reporte.solicitudes().canceladas());
        assertEquals(0L, reporte.solicitudes().reprogramadas());
        assertEquals(1L, reporte.compras().cantidad());
        assertEquals(new BigDecimal("25.00"), reporte.compras().montoDeclarado());
        assertFalse(reporte.compras().montosVerificados());
        assertEquals(1, reporte.compras().porEstado().size());
        assertEquals("PENDIENTE", reporte.compras().porEstado().get(0).estado());
        assertEquals(1L, reporte.compras().porEstado().get(0).cantidad());
        assertEquals(1, reporte.compras().productosMasComprados().size());
        assertEquals("AL-1", reporte.compras().productosMasComprados().get(0).productoId());
        assertEquals(2L, reporte.compras().productosMasComprados().get(0).unidades());
        assertEquals(3L, reporte.inventario().productos());
        assertEquals(35L, reporte.inventario().unidadesEnStock());
        assertEquals(2L, reporte.inventario().productosCriticos());
        assertEquals(15, reporte.inventario().umbralStockCritico());
        assertEquals(new BigDecimal("20000.00"),
                reporte.inventario().valorInventarioReferencial());
        assertEquals(2L, reporte.inventario().categorias());
    }

    @Test
    void reporteAplicaFechasInclusivasEnSolicitudesYCompras() {
        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 12, 7);
        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();
        when(solicitudRepository
                .findByFechaCreacionGreaterThanEqualAndFechaCreacionLessThan(inicio, finExclusivo))
                .thenReturn(List.of());
        when(compraRepository.findByFechaGreaterThanEqualAndFechaLessThan(inicio, finExclusivo))
                .thenReturn(List.of());
        when(productoRepository.findAll()).thenReturn(List.of());

        var reporte = reporteService.generar(desde, hasta);

        assertEquals(desde, reporte.desde());
        assertEquals(hasta, reporte.hasta());
        verify(solicitudRepository)
                .findByFechaCreacionGreaterThanEqualAndFechaCreacionLessThan(inicio, finExclusivo);
        verify(compraRepository)
                .findByFechaGreaterThanEqualAndFechaLessThan(inicio, finExclusivo);
    }

    @Test
    void reporteOrdenaYLimitaLosProductosMasCompradosACinco() {
        Compra compra = compra();
        compra.setDetalles(List.of(
                detalle("P-1", 2),
                detalle("P-2", 6),
                detalle("P-2", 1),
                detalle("P-3", 6),
                detalle("P-4", 1),
                detalle("P-5", 3),
                detalle("P-6", 4)));
        when(solicitudRepository.findAllByOrderByFechaHoraAscIdAsc())
                .thenReturn(List.of());
        when(compraRepository.findAll()).thenReturn(List.of(compra));
        when(productoRepository.findAll()).thenReturn(List.of());

        var reporte = reporteService.generar(null, null);

        assertEquals(5, reporte.compras().productosMasComprados().size());
        assertEquals(List.of("P-2", "P-3", "P-6", "P-5", "P-1"),
                reporte.compras().productosMasComprados().stream()
                        .map(producto -> producto.productoId())
                        .toList());
        assertEquals(7, reporte.compras().productosMasComprados().get(0).unidades());
    }

    private Solicitud solicitud(EstadoSolicitud estado) {
        Solicitud solicitud = new Solicitud();
        solicitud.setEstado(estado);
        return solicitud;
    }

    private Compra compra() {
        Compra compra = new Compra();
        compra.setEstado("PENDIENTE");
        compra.setTotal(new BigDecimal("25.00"));
        DetalleCompra detalle = new DetalleCompra();
        detalle.setProductoId("AL-1");
        detalle.setNombre("Alimento");
        detalle.setCantidad(2);
        detalle.setSubtotal(new BigDecimal("25.00"));
        compra.setDetalles(List.of(detalle));
        return compra;
    }

    private Producto producto(String categoria, int stock, String precio) {
        return Producto.builder()
                .categoria(categoria)
                .stock(stock)
                .precio(new BigDecimal(precio))
                .build();
    }

    private DetalleCompra detalle(String productoId, int cantidad) {
        DetalleCompra detalle = new DetalleCompra();
        detalle.setProductoId(productoId);
        detalle.setNombre("Producto " + productoId);
        detalle.setCantidad(cantidad);
        detalle.setSubtotal(BigDecimal.valueOf(cantidad));
        return detalle;
    }
}
