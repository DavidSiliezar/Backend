package ApiFleetManager.FleetManager.Gasolinera.Entity;

import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.Date;

/** Gasolinera del catalogo. Las cargas de combustible la referencian por FK_GASOLINERA. */
@Data
@Entity
@Table(name = "TBL_GASOLINERA", indexes = {
        @Index(name = "IDX_GASOLINERA_NOMBRE", columnList = "NOMBRE")
})
public class GasolineraEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_GASOLINERA")
    private Integer idGasolinera;

    @Column(name = "NOMBRE", nullable = false, length = 100)
    private String nombre;

    @Column(name = "DIRECCION", length = 250)
    private String direccion;

    @Column(name = "PAIS", nullable = false, length = 2)
    private String pais = "SV";

    @Column(name = "TELEFONO", length = 20)
    private String telefono;

    /** 1 = activa (aparece al registrar cargas), 0 = inactiva (se conserva el historial). */
    @Column(name = "ACTIVA", nullable = false)
    private Integer activa = 1;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_CREACION", nullable = false)
    private Date fechaCreacion = new Date();

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_USUARIO_CREO")
    private UsuarioEntity usuarioCreo;
}
