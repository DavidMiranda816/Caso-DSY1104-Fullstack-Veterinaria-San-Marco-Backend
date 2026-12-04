package cl.veterinariasanmarcos.veterinaria_backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.veterinariasanmarcos.veterinaria_backend.model.EspecieMascota;

public interface EspecieMascotaRepository extends JpaRepository<EspecieMascota, Long> {
    List<EspecieMascota> findAllByOrderByCodigoAsc();
    Optional<EspecieMascota> findByCodigo(String codigo);
}
