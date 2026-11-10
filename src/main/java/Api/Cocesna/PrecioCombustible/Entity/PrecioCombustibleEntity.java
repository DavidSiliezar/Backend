package Api.Cocesna.PrecioCombustible.Entity;

import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.math.BigDecimal;
import java.util.Date;

/** Precio vigente del galon por tipo de combustible (Diésel, Gasolina Regular, Gasolina Súper). */
@Data
@Entity
@Table(name = "TBL_PRECIOCOMBUSTIBLE")
public class PrecioCombustibleEntity {

    @Id
    @Column(name = "TIPOCOMBUSTIBLE", length = 30)
    private String tipoCombustible;

    @Column(name = "PRECIO", nullable = false, precision = 7, scale = 3)
    private BigDecimal precio;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_USUARIO_ACTUALIZO")
    private UsuarioEntity usuarioActualizo;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_ACTUALIZACION", nullable = false)
    private Date fechaActualizacion = new Date();
}
