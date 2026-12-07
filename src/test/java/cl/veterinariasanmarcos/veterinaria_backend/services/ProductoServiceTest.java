package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import cl.veterinariasanmarcos.veterinaria_backend.dto.ProductoRequest;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;
import cl.veterinariasanmarcos.veterinaria_backend.mapper.ProductoMapper;
import cl.veterinariasanmarcos.veterinaria_backend.model.Producto;
import cl.veterinariasanmarcos.veterinaria_backend.repository.ProductoRepository;

@ExtendWith(MockitoExtension.class)
class ProductoServiceTest {

    @Mock
    private ProductoRepository productoRepository;

    private ProductoService productoService;

    @BeforeEach
    void setUp() {
        productoService = new ProductoService(
                productoRepository,
                new ProductoMapper(),
                new PoliticaStockCritico());
    }

    @Test
    void crearProductoMapeaCamposAdministrativosYPublicos() {
        ProductoRequest request = request();
        request.setDescripcion("Alimento para perro");
        request.setImagen("https://example.com/alimento.jpg");
        when(productoRepository.saveAndFlush(any(Producto.class)))
                .thenAnswer(invocation -> {
                    Producto producto = invocation.getArgument(0);
                    producto.setId(5L);
                    return producto;
                });

        var response = productoService.crear(request);

        assertEquals(5L, response.getId());
        assertEquals("Alimento premium", response.getNombre());
        assertEquals("Alimento", response.getCategoria());
        assertEquals("Alimento para perro", response.getDescripcion());
        assertEquals(new BigDecimal("24990"), response.getPrecio());
        assertEquals("https://example.com/alimento.jpg", response.getImagen());
        assertEquals(10, response.getStock());
    }

    @Test
    void actualizarConservaDescripcionEImagenNoIncluidasEnElFormularioAdmin() {
        Producto existente = Producto.builder()
                .id(5L)
                .nombre("Anterior")
                .categoria("Alimento")
                .descripcion("Descripción pública")
                .imagen("https://example.com/anterior.jpg")
                .precio(new BigDecimal("1000"))
                .stock(1)
                .build();
        when(productoRepository.findById(5L)).thenReturn(Optional.of(existente));
        when(productoRepository.saveAndFlush(any(Producto.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = productoService.actualizar(5L, request());

        assertEquals("Alimento premium", response.getNombre());
        assertEquals("Descripción pública", response.getDescripcion());
        assertEquals("https://example.com/anterior.jpg", response.getImagen());
    }

    @Test
    void actualizarProductoInexistenteDevuelve404() {
        when(productoRepository.findById(404L)).thenReturn(Optional.empty());

        ApplicationException exception = assertThrows(
                ApplicationException.class,
                () -> productoService.actualizar(404L, request()));

        assertEquals(ApplicationException.Type.NOT_FOUND, exception.getType());
    }

    @Test
    void listarCriticosUsaUmbralQuinceYOrdenDeMenorStock() {
        when(productoRepository.findByStockLessThanEqualOrderByStockAscIdAsc(15))
                .thenReturn(List.of(producto(1L, 0), producto(2L, 15)));

        var response = productoService.listarCriticos();

        assertEquals(List.of(1L, 2L), response.stream()
                .map(producto -> producto.getId())
                .toList());
        assertEquals(List.of(0, 15), response.stream()
                .map(producto -> producto.getStock())
                .toList());
        verify(productoRepository)
                .findByStockLessThanEqualOrderByStockAscIdAsc(15);
    }

    private Producto producto(Long id, int stock) {
        return Producto.builder()
                .id(id)
                .nombre("Producto " + id)
                .categoria("Alimento")
                .precio(BigDecimal.ONE)
                .stock(stock)
                .build();
    }

    private ProductoRequest request() {
        ProductoRequest request = new ProductoRequest();
        request.setNombre(" Alimento premium ");
        request.setCategoria(" Alimento ");
        request.setPrecio(new BigDecimal("24990"));
        request.setStock(10);
        return request;
    }
}
