package Api.Cocesna.Uso.Entity;

import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/** Conductor de un uso de vehiculo. Un uso puede tener varios; cada uno con sus iniciales y su firma. */
@Data
@Entity
@Table(name = "TBL_USOCONDUCTOR")
public class UsoConductorEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_USOCONDUCTOR")
    private Integer idUsoConductor;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "FK_USO", nullable = false)
    private UsoVehiculoEntity uso;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "FK_USUARIO", nullable = false)
    private UsuarioEntity usuario;

    /** Iniciales en alfabeto aeronautico (ej. "Delta Sierra"). */
    @Column(name = "INICIALES", nullable = false, length = 60)
    private String iniciales;

    /** Firma digital de salida (imagen en Cloudinary). */
    @Column(name = "FIRMA_SALIDA_URL", length = 500)
    private String firmaSalidaUrl;

    /** Firma digital de llegada (imagen en Cloudinary). */
    @Column(name = "FIRMA_LLEGADA_URL", length = 500)
    private String firmaLlegadaUrl;

    /** 1 = el que registro la salida; los demas son acompanantes. */
    @Column(name = "ES_PRINCIPAL", nullable = false)
    private Integer esPrincipal = 0;
}
