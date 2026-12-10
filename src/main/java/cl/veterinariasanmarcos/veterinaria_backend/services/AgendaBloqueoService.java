package cl.veterinariasanmarcos.veterinaria_backend.services;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.repository.AgendaBloqueoRepository;

@Service
public class AgendaBloqueoService {
    private static final Byte AGENDA_ID = 1;
    private final AgendaBloqueoRepository bloqueos;

    public AgendaBloqueoService(AgendaBloqueoRepository bloqueos) {
        this.bloqueos = bloqueos;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void adquirir() {
        bloqueos.findByIdForUpdate(AGENDA_ID).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "La agenda no está disponible para reservas"));
    }
}
