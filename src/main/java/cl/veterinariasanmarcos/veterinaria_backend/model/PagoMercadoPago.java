package cl.veterinariasanmarcos.veterinaria_backend.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "pagos_mercado_pago")
@Getter
@Setter
@NoArgsConstructor
public class PagoMercadoPago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "compra_id", nullable = false, unique = true)
    private Compra compra;

    @Column(name = "orden_mp_id", length = 100, unique = true)
    private String ordenMpId;

    @Column(name = "clave_idempotencia", length = 36,
            nullable = false, unique = true)
    private String claveIdempotencia;

    @Column(name = "referencia_externa", length = 64,
            nullable = false, unique = true)
    private String referenciaExterna;

    @Column(name = "checkout_url", length = 2048)
    private String checkoutUrl;

    @Column(name = "solicitud_json",
            nullable = false,
            columnDefinition = "TEXT")
    private String solicitudJson;

    @Column(nullable = false, length = 40)
    private String estado = "CREANDO";

    @Column(name = "stock_liberado", nullable = false)
    private boolean stockLiberado = false;

    @Column(name = "fecha_actualizacion", nullable = false)
    private LocalDateTime fechaActualizacion = LocalDateTime.now();
}
