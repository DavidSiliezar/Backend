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

    /** Datos para el SAP y el reporte de combustible por sitio. */
    @Column(name = "CUENTA_CONTABLE", length = 20)
    private String cuentaContable;

    @Column(name = "CENTRO_COSTO", length = 20)
    private String centroCosto;

    /** Hoja del Excel de combustible a la que pertenece (Torre y DVOR comparten hoja). */
    @Column(name = "HOJA_REPORTE", length = 60)
    private String hojaReporte;

    @Column(name = "ORDEN_REPORTE")
    private Integer ordenReporte;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_CREACION", nullable = false)
    private Date fechaCreacion = new Date();
}
