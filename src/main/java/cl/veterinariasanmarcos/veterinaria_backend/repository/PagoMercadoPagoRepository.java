package cl.veterinariasanmarcos.veterinaria_backend.repository;

import cl.veterinariasanmarcos.veterinaria_backend.model.PagoMercadoPago;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface PagoMercadoPagoRepository
        extends JpaRepository<PagoMercadoPago, Long> {

    Optional<PagoMercadoPago> findByCompraId(Long compraId);

    Optional<PagoMercadoPago> findByOrdenMpId(String ordenMpId);

    Optional<PagoMercadoPago> findByReferenciaExterna(
            String referenciaExterna);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PagoMercadoPago p WHERE p.compra.id = :compraId")
    Optional<PagoMercadoPago> bloquearPorCompraId(
            @Param("compraId") Long compraId);

    @Query("""
        SELECT p.compra.id, p.compra.usuario.id
        FROM PagoMercadoPago p
        WHERE p.estado = 'CREADA'
          AND p.ordenMpId IS NOT NULL
          AND p.stockLiberado = false
        ORDER BY p.fechaActualizacion ASC, p.id ASC
        """)
    java.util.List<Object[]> buscarPendientes(
        org.springframework.data.domain.Pageable pageable);

}
