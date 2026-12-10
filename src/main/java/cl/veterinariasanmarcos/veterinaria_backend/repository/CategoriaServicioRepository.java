package cl.veterinariasanmarcos.veterinaria_backend.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.model.CategoriaServicio;

public interface CategoriaServicioRepository extends JpaRepository<CategoriaServicio, Long> {
    Optional<CategoriaServicio> findByNombre(String nombre);
}
