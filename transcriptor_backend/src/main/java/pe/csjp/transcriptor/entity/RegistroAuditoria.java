package pe.csjp.transcriptor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Quién hizo qué y cuándo: cargas, cambios, validaciones y descargas. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "registro_auditoria", indexes = @Index(name = "ix_auditoria_entidad", columnList = "entidad, entidadId"))
public class RegistroAuditoria extends EntidadBase {

    @Column(nullable = false, length = 120)
    private String usuario;

    @Column(nullable = false, length = 60)
    private String accion;

    @Column(nullable = false, length = 60)
    private String entidad;

    private Long entidadId;

    @Column(length = 2000)
    private String detalle;
}
