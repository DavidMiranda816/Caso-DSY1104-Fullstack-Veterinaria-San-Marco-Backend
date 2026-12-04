package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import cl.veterinariasanmarcos.veterinaria_backend.dto.ServicioRequest;
import cl.veterinariasanmarcos.veterinaria_backend.mapper.ServicioMapper;
import cl.veterinariasanmarcos.veterinaria_backend.model.*;
import cl.veterinariasanmarcos.veterinaria_backend.repository.*;

@ExtendWith(MockitoExtension.class)
class ServicioServiceTest {
    @Mock ServicioRepository servicios;
    @Mock CategoriaServicioRepository categorias;
    @Mock EspecieServicioRepository especies;
    ServicioService service;

    @BeforeEach void setUp() { service = new ServicioService(servicios, categorias, especies, new ServicioMapper()); }

    @Test void crearNormalizaCodigoYConservaDatos() {
        ServicioRequest r = request();
        when(servicios.existsByCodigoIgnoreCase("SV001")).thenReturn(false);
        when(categorias.findByNombre("Consultas")).thenReturn(Optional.of(CategoriaServicio.builder().id(1L).nombre("Consultas").build()));
        when(especies.findByNombreIn(List.of("Perro / Gato"))).thenReturn(List.of(EspecieServicio.builder().id(1L).nombre("Perro / Gato").build()));
        when(servicios.saveAndFlush(any())).thenAnswer(i -> { Servicio s = i.getArgument(0); s.setId(1L); return s; });
        var response = service.crear(r);
        assertEquals("SV001", response.getCodigo());
        assertEquals(30, response.getDuracionMinutos());
        assertEquals(new BigDecimal("15000"), response.getPrecio());
    }

    @Test void codigoDuplicadoDevuelve409() {
        when(servicios.existsByCodigoIgnoreCase("SV001")).thenReturn(true);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.crear(request()));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verifyNoInteractions(categorias, especies);
    }

    @Test void categoriaInexistenteDevuelve404() {
        when(servicios.existsByCodigoIgnoreCase("SV001")).thenReturn(false);
        when(categorias.findByNombre("Consultas")).thenReturn(Optional.empty());
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.crear(request()));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test void eliminarDesactivaSinBorrar() {
        Servicio s = Servicio.builder().id(1L).activo(true).build();
        when(servicios.findById(1L)).thenReturn(Optional.of(s));
        service.desactivar(1L);
        assertFalse(s.getActivo());
        verify(servicios).saveAndFlush(s);
        verify(servicios, never()).delete(any());
    }

    private ServicioRequest request() {
        ServicioRequest r = new ServicioRequest(); r.setCodigo(" sv001 "); r.setNombre("Consulta general");
        r.setCategoria("Consultas"); r.setEspecies(List.of("Perro / Gato")); r.setDuracionMinutos(30);
        r.setPrecio(new BigDecimal("15000")); return r;
    }
}
