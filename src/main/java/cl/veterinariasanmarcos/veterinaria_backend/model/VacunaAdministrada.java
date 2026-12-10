package cl.veterinariasanmarcos.veterinaria_backend.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.AccessLevel;

@Entity
@Table(name = "vacunas_administradas", uniqueConstraints = {
        @UniqueConstraint(name = "uq_vacunas_administradas_referencia", columnNames = "referencia_original_id"),
        @UniqueConstraint(name = "uq_vacunas_administradas_id_atencion", columnNames = { "id", "atencion_id" })
})
@Getter
@Setter
@NoArgsConstructor
public class VacunaAdministrada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "atencion_id", nullable = false, updatable = false)
    private AtencionClinica atencion;

    @Column(name = "nombre_historico", nullable = false, length = 200)
    private String nombreHistorico;

    @Column(name = "codigo_historico", length = 100)
    private String codigoHistorico;

    @Column(name = "fecha_administracion", nullable = false)
    private LocalDate fechaAdministracion;

    @Column(name = "proxima_dosis")
    private LocalDate proximaDosis;

    @Column(name = "vencimiento_producto")
    private LocalDate vencimientoProducto;

    @Column(length = 100)
    private String lote;

    @Column(length = 100)
    private String dosis;

    @Column(length = 4000)
    private String observaciones;

    @Column(nullable = false)
    private boolean vigente = true;

    @Column(name = "fecha_anulacion")
    private LocalDateTime fechaAnulacion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "anulado_por_usuario_id")
    private Usuario anuladoPor;

    @Column(name = "motivo_anulacion", length = 500)
    private String motivoAnulacion;

    @Setter(AccessLevel.NONE)
    @Column(name = "referencia_original_id", updatable = false)
    private Long referenciaOriginalId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(name = "referencia_original_id", referencedColumnName = "id", insertable = false, updatable = false),
            @JoinColumn(name = "atencion_id", referencedColumnName = "atencion_id", insertable = false, updatable = false)
    })
    private VacunaAdministrada referenciaOriginal;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registrado_por_usuario_id", nullable = false, updatable = false)
    private Usuario registradoPor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actualizado_por_usuario_id", nullable = false)
    private Usuario actualizadoPor;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @Column(name = "fecha_actualizacion", nullable = false)
    private LocalDateTime fechaActualizacion;

    @Version
    @Column(nullable = false)
    private Long version;

    public void setReferenciaOriginal(VacunaAdministrada referenciaOriginal) {
        Long idOriginal = referenciaOriginal == null ? null
                : Objects.requireNonNull(referenciaOriginal.getId(), "La línea original debe estar persistida");
        if (version != null && !Objects.equals(referenciaOriginalId, idOriginal)) {
            throw new IllegalStateException("La referencia original de una línea persistida es inmutable");
        }
        this.referenciaOriginalId = idOriginal;
        this.referenciaOriginal = referenciaOriginal;
    }

    @PrePersist
    void registrarCreacion() {
        LocalDateTime ahora = ahora();
        fechaCreacion = ahora;
        fechaActualizacion = ahora;
    }

    @PreUpdate
    void registrarActualizacion() {
        fechaActualizacion = ahora();
    }

    private static LocalDateTime ahora() {
        return LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
    }
}
