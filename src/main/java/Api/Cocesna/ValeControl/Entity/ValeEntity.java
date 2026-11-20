package Api.Cocesna.ValeControl.Entity;

import Api.Cocesna.Factura.Entity.FacturaCombustibleEntity;
import Api.Cocesna.Sitio.Entity.SitioEntity;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.time.LocalDate;
import java.util.Date;

/**
 * Un vale fisico de combustible. El CODIGO (correlativo) es libre: letras y numeros los digita el usuario.
 * Denominaciones: $5, $10 y $20. TIPO (AC = $20, AB = $10, FF = $5) es solo una sugerencia editable.
 */
@Data
@Entity
@Table(name = "TBL_VALE")
public class ValeEntity {

    public static final String DISPONIBLE = "DISPONIBLE";
    public static final String ASIGNADO = "ASIGNADO";
    public static final String USADO = "USADO";
    public static final String ANULADO = "ANULADO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_VALE")
    private Integer idVale;

    @Column(name = "CODIGO", nullable = false, length = 30)
    private String codigo;

    @Column(name = "DENOMINACION", nullable = false)
    private Integer denominacion;

    @Column(name = "TIPO", length = 10)
    private String tipo;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_COMPRA")
    private CompraValesEntity compra;

    @Column(name = "ESTADO", nullable = false, length = 12)
    private String estado = DISPONIBLE;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_VEHICULO")
    private VehiculoEntity vehiculo;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_SITIO")
    private SitioEntity sitio;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_FACTURA")
    private FacturaCombustibleEntity factura;

    @Column(name = "FECHA_ASIGNACION")
    private LocalDate fechaAsignacion;

    @Column(name = "FECHA_USO")
    private LocalDate fechaUso;

    @Column(name = "OBSERVACIONES", length = 300)
    private String observaciones;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_USUARIO_REGISTRA")
    private UsuarioEntity registradaPor;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_REGISTRO", nullable = false)
    private Date fechaRegistro = new Date();
}
