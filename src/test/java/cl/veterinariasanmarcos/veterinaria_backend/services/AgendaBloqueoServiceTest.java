package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.model.AgendaBloqueo;
import cl.veterinariasanmarcos.veterinaria_backend.repository.AgendaBloqueoRepository;

@ExtendWith(MockitoExtension.class)
class AgendaBloqueoServiceTest {
    @Mock
    private AgendaBloqueoRepository bloqueos;

    @Test
    void adquiereLaFilaSingleton() {
        when(bloqueos.findByIdForUpdate((byte) 1)).thenReturn(Optional.of(new AgendaBloqueo()));

        new AgendaBloqueoService(bloqueos).adquirir();

        verify(bloqueos).findByIdForUpdate((byte) 1);
    }

    @Test
    void rechazaLaAusenciaDeLaFilaSingletonCon503() {
        when(bloqueos.findByIdForUpdate((byte) 1)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> new AgendaBloqueoService(bloqueos).adquirir());

        assertEquals(503, exception.getStatusCode().value());
    }
}
