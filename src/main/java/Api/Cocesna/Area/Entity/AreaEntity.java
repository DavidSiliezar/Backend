package Api.Cocesna.Area.Entity;

import jakarta.persistence.*;
import lombok.Data;

import java.util.Date;

/** Area o unidad responsable de un grupo de vehiculos (ej.: Electromecanica / GEES). */
@Data
@Entity
@Table(name = "TBL_AREA")
public class AreaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_AREA")
    private Integer idArea;

    @Column(name = "NOMBRE", nullable = false, length = 80)
    private String nombre;

    @Column(name = "SIGLAS", length = 20)
    private String siglas;

    @Column(name = "ENCARGADO", length = 120)
    private String encargado;

    /** 1 = disponible al elegirla; 0 = oculta (se conservan los vehiculos que ya la tienen). */
    @Column(name = "ACTIVO", nullable = false)
    private Integer activo = 1;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_CREACION", nullable = false)
    private Date fechaCreacion = new Date();
}
