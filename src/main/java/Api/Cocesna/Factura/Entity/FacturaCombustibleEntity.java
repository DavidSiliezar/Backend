package Api.Cocesna.Factura.Entity;

import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.time.LocalDate;
import java.util.Date;

/**
 * Datos de una factura fisica de la gasolinera (Puma Ilopango). Una factura = una placa = una carga pagada con vales.
 * FOVIAL y COTRANS (en el Excel antiguo "AD-Valorem") se guardan como el TOTAL impreso en la factura.
 */
@Data
@Entity
@Table(name = "TBL_FACTURACOMBUSTIBLE")
public class FacturaCombustibleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_FACTURA")
    private Integer idFactura;

    @Column(name = "NUMERO_FACTURA", nullable = false, length = 30)
    private String numeroFactura;

    @Column(name = "FECHA_EMISION", nullable = false)
    private LocalDate fechaEmision;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "FK_VEHICULO", nullable = false)
    private VehiculoEntity vehiculo;

    @Column(name = "TIPO_COMBUSTIBLE", length = 30)
    private String tipoCombustible;

    @Column(name = "GALONES", nullable = false, precision = 10, scale = 4)
    private java.math.BigDecimal galones;

    /** Precio por galon SIN impuestos. */
    @Column(name = "PRECIO_GALON", nullable = false, precision = 10, scale = 4)
    private java.math.BigDecimal precioGalon;

    @Column(name = "FOVIAL", nullable = false, precision = 10, scale = 4)
    private java.math.BigDecimal fovial = java.math.BigDecimal.ZERO;

    @Column(name = "COTRANS", nullable = false, precision = 10, scale = 4)
    private java.math.BigDecimal cotrans = java.math.BigDecimal.ZERO;

    @Column(name = "TOTAL", nullable = false, precision = 10, scale = 2)
    private java.math.BigDecimal total;

    @Column(name = "CUPONES", length = 300)
    private String cupones;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_USUARIO_REGISTRA")
    private UsuarioEntity registradaPor;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_REGISTRO", nullable = false)
    private Date fechaRegistro = new Date();
}
