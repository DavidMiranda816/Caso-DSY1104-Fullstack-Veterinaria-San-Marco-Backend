package cl.veterinariasanmarcos.veterinaria_backend.config;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.controller.ProductoController;
import cl.veterinariasanmarcos.veterinaria_backend.controller.SolicitudController;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApiExceptionHandler;
import cl.veterinariasanmarcos.veterinaria_backend.services.ProductoService;
import cl.veterinariasanmarcos.veterinaria_backend.services.SolicitudService;

// Prueba el alcance de los resolutores MVC sin contexto Spring, seguridad ni base de datos.
class SolicitudExceptionScopeTest {
    private MockMvc mvc;
    private ProductoService productos;
    private SolicitudService solicitudes;

    @BeforeEach
    void preparar() {
        productos = mock(ProductoService.class);
        solicitudes = mock(SolicitudService.class);
        mvc = MockMvcBuilders.standaloneSetup(new ProductoController(productos), new SolicitudController(solicitudes))
                .setControllerAdvice(new ApiExceptionHandler()).build();
    }

    @Test
    void jsonIlegibleDeSolicitudesIncluyeMensaje() throws Exception {
        mvc.perform(post("/api/v1/solicitudes").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El cuerpo JSON, el estado o la fecha tienen un formato inválido"));
        verifyNoInteractions(solicitudes, productos);
    }

    @Test
    void jsonIlegibleDeOtroModuloConservaLaResolucionPredeterminada() throws Exception {
        mvc.perform(post("/api/v1/productos").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""))
                .andExpect(result -> assertInstanceOf(HttpMessageNotReadableException.class, result.getResolvedException()));
        verifyNoInteractions(solicitudes, productos);
    }

    @Test
    void validacionDeOtroModuloConservaElMensajeOriginal() throws Exception {
        mvc.perform(post("/api/v1/productos").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("Datos de entrada inválidos"));
        verifyNoInteractions(productos);
    }

    @Test
    void errorDeNegocioDeOtroModuloConservaCodigoYMensaje() throws Exception {
        when(productos.listar()).thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Conflicto de prueba"));
        mvc.perform(get("/api/v1/productos"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.mensaje").value("Conflicto de prueba"));
    }

    @Test
    void integridadDeOtroModuloConservaEl409Original() throws Exception {
        when(productos.listar()).thenThrow(new DataIntegrityViolationException("Conflicto de prueba"));
        mvc.perform(get("/api/v1/productos"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("Los datos entran en conflicto con un registro existente"));
    }

    @Test
    void bloqueoTransitorioDeAgendaDevuelve503() throws Exception {
        when(productos.listar()).thenThrow(new CannotAcquireLockException("mutex ocupado"));

        mvc.perform(get("/api/v1/productos"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.mensaje").value(
                        "No fue posible procesar la reserva en este momento. Intente nuevamente."));
    }
}
