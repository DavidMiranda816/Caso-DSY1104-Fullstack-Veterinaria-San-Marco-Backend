package cl.veterinariasanmarcos.veterinaria_backend.services;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import cl.veterinariasanmarcos.veterinaria_backend.dto.ServicioRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.ServicioResponse;
import cl.veterinariasanmarcos.veterinaria_backend.mapper.ServicioMapper;
import cl.veterinariasanmarcos.veterinaria_backend.model.*;
import cl.veterinariasanmarcos.veterinaria_backend.repository.*;

@Service @Transactional
public class ServicioService {
    private final ServicioRepository servicios;
    private final CategoriaServicioRepository categorias;
    private final EspecieServicioRepository especies;
    private final ServicioMapper mapper;
    private final ObjectProvider<AgendaBloqueoService> agendaBloqueo;

    ServicioService(ServicioRepository servicios, CategoriaServicioRepository categorias,
            EspecieServicioRepository especies, ServicioMapper mapper) {
        this(servicios, categorias, especies, mapper, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public ServicioService(ServicioRepository servicios, CategoriaServicioRepository categorias,
            EspecieServicioRepository especies, ServicioMapper mapper, ObjectProvider<AgendaBloqueoService> agendaBloqueo) {
        this.servicios = servicios; this.categorias = categorias; this.especies = especies; this.mapper = mapper;
        this.agendaBloqueo = agendaBloqueo;
    }

    @Transactional(readOnly = true)
    public List<ServicioResponse> listar(boolean soloActivos) {
        return (soloActivos ? servicios.findAllByActivoTrueOrderByCategoriaNombreAscNombreAsc() : servicios.findAll())
                .stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ServicioResponse obtener(Long id, boolean soloActivos) {
        Servicio s = soloActivos ? servicios.findByIdAndActivoTrue(id).orElseThrow(this::noEncontrado)
                : servicios.findById(id).orElseThrow(this::noEncontrado);
        return mapper.toResponse(s);
    }

    public ServicioResponse crear(ServicioRequest r) { return guardar(new Servicio(), r); }

    public ServicioResponse actualizar(Long id, ServicioRequest r) {
        adquirirBloqueo();
        return guardar((bloqueoConfigurado() ? servicios.findByIdForUpdate(id) : servicios.findById(id))
                .orElseThrow(this::noEncontrado), r);
    }

    public void desactivar(Long id) {
        adquirirBloqueo();
        Servicio s = (bloqueoConfigurado() ? servicios.findByIdForUpdate(id) : servicios.findById(id))
                .orElseThrow(this::noEncontrado);
        s.setActivo(false); servicios.saveAndFlush(s);
    }

    private ServicioResponse guardar(Servicio s, ServicioRequest r) {
        String codigo = r.getCodigo().trim().toUpperCase(Locale.ROOT);
        if (s.getId() == null ? servicios.existsByCodigoIgnoreCase(codigo) : servicios.existsByCodigoIgnoreCaseAndIdNot(codigo, s.getId()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El código de servicio ya está registrado");
        CategoriaServicio c = categorias.findByNombre(r.getCategoria().trim()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Categoría de servicio no encontrada"));
        List<String> nombres = r.getEspecies().stream().map(String::trim).distinct().toList();
        List<EspecieServicio> found = especies.findByNombreIn(nombres);
        if (found.size() != nombres.size()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Especie de servicio no encontrada");
        s.setCodigo(codigo); s.setNombre(r.getNombre().trim()); s.setCategoria(c);
        s.setEspecies(new LinkedHashSet<>(found)); s.setDuracionMinutos(r.getDuracionMinutos());
        s.setPrecio(r.getPrecio()); s.setObservaciones(r.getObservaciones() == null ? null : r.getObservaciones().trim());
        if (s.getActivo() == null) s.setActivo(true);
        if (s.getId() == null) {
            s.setRequiereCoordinacion(Boolean.TRUE.equals(r.getRequiereCoordinacion()));
        } else if (r.getRequiereCoordinacion() != null) {
            s.setRequiereCoordinacion(r.getRequiereCoordinacion());
        }
        return mapper.toResponse(servicios.saveAndFlush(s));
    }

    private ResponseStatusException noEncontrado() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "Servicio no encontrado"); }

    private void adquirirBloqueo() {
        if (agendaBloqueo != null) {
            agendaBloqueo.getObject().adquirir();
        }
    }

    private boolean bloqueoConfigurado() {
        return agendaBloqueo != null;
    }
}
