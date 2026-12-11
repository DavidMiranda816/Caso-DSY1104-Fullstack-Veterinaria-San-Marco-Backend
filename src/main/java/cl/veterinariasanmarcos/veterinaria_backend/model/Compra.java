package cl.veterinariasanmarcos.veterinaria_backend.model;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.*;
@Entity @Table(name="compras") @Getter @Setter @NoArgsConstructor
public class Compra {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="usuario_id",nullable=false) private Usuario usuario;
 @Column(nullable=false) private LocalDateTime fecha;
 @Column(nullable=false,length=20) private String estado;
 @Column(nullable=false,precision=19,scale=2) private BigDecimal total;
 @Column(name="precios_verificados",nullable=false) private boolean preciosVerificados;
 @Enumerated(EnumType.STRING) @Column(name="medio_pago",length=30) private MedioPago medioPago;
 @Column(name="estado_pago",length=20,nullable=false) private String estadoPago="PENDIENTE";
 @Column(name="clave_solicitud",length=36) private String claveSolicitud;
 @OneToMany(mappedBy="compra",cascade=CascadeType.ALL) private List<DetalleCompra> detalles=new ArrayList<>();
 public void agregar(DetalleCompra detalle){ detalle.setCompra(this); detalles.add(detalle); }
}
