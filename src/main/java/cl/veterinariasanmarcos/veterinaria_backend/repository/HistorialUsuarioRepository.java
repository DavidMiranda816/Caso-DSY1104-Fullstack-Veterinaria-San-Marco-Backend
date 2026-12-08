package cl.veterinariasanmarcos.veterinaria_backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.veterinariasanmarcos.veterinaria_backend.model.HistorialUsuario;

public interface HistorialUsuarioRepository extends JpaRepository<HistorialUsuario, Long> {
}
