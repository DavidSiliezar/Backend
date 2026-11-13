package Api.Cocesna.Sitio.Entity;

import jakarta.persistence.*;
import lombok.Data;

import java.util.Date;

/** Sitio (destino) fijo de la estacion. Sin mapa: solo nombre; el admin puede agregar mas. */
@Data
@Entity
@Table(name = "TBL_SITIO")
public class SitioEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_SITIO")
    private Integer idSitio;

    @Column(name = "NOMBRE", nullable = false, length = 120)
    private String nombre;

    /** 1 = disponible al elegir destino, 0 = oculto (se conserva el historial de usos). */
    @Column(name = "ACTIVO", nullable = false)
    private Integer activo = 1;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_CREACION", nullable = false)
    private Date fechaCreacion = new Date();
}
