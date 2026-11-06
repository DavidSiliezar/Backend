package ApiFleetManager.FleetManager.Falla.Entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

/** Categoría de falla del catálogo (las iniciales y las que agregan admin/técnico desde la web). */
@Data
@Entity
@Table(name = "TBL_CATEGORIAFALLA")
public class CategoriaFallaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_CATEGORIA")
    private Integer idCategoria;

    /** Valor que se guarda en TBL_FALLA.CATEGORIA (mayúsculas, sin tildes ni espacios). */
    @Column(name = "CLAVE", nullable = false, unique = true, length = 30)
    private String clave;

    /** Texto que ven los usuarios. */
    @Column(name = "NOMBRE", nullable = false, length = 50)
    private String nombre;

    @Column(name = "FECHA_CREACION", nullable = false)
    private LocalDateTime fechaCreacion;
}
