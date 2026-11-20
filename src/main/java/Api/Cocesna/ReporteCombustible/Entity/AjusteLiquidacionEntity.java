package Api.Cocesna.ReporteCombustible.Entity;

import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.math.BigDecimal;
import java.util.Date;

/**
 * Ajuste de rendimiento (km por galon) y/o precio unitario de un vehiculo en un mes, para que la liquidacion cuadre con los
 * vales pedidos. Queda registrado con su motivo y quien lo hizo; los reportes de sitios usan el valor ajustado.
 */
@Data
@Entity
@Table(name = "TBL_AJUSTELIQUIDACION")
public class AjusteLiquidacionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_AJUSTE")
    private Integer idAjuste;

    /** "yyyy-MM" */
    @Column(name = "MES", nullable = false, length = 7)
    private String mes;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "FK_VEHICULO", nullable = false)
    private VehiculoEntity vehiculo;

    @Column(name = "RENDIMIENTO", precision = 10, scale = 4)
    private BigDecimal rendimiento;

    @Column(name = "PRECIO", precision = 10, scale = 4)
    private BigDecimal precio;

    @Column(name = "MOTIVO", nullable = false, length = 300)
    private String motivo;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_USUARIO")
    private UsuarioEntity registradoPor;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_REGISTRO", nullable = false)
    private Date fechaRegistro = new Date();
}
