package pe.gob.pj.csjpuno.sira.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Registro de solo inserción: quién hizo qué y cuándo. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "registro_auditoria", indexes = @Index(name = "ix_auditoria_entidad", columnList = "entidad, entidadId"))
public class RegistroAuditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Instant fecha;

    @Column(nullable = false, length = 120)
    private String usuario;

    @Column(nullable = false, length = 60)
    private String accion;

    @Column(nullable = false, length = 60)
    private String entidad;

    private Long entidadId;

    @Column(length = 2000)
    private String detalle;

    @PrePersist
    void alCrear() {
        fecha = Instant.now();
    }
}
