package Api.Cocesna.Vale.Entity;

import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.math.BigDecimal;

/** Una placa dentro de la solicitud: cuantos vales de 5, de 10 y de 20 necesita. */
@Data
@Entity
@Table(name = "TBL_SOLICITUDVALEDETALLE")
public class SolicitudValeDetalleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_DETALLE")
    private Integer idDetalle;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "FK_SOLICITUDVALE", nullable = false)
    private SolicitudValeEntity solicitud;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "FK_VEHICULO", nullable = false)
    private VehiculoEntity vehiculo;

    @Column(name = "VALES_5", nullable = false)
    private Integer vales5 = 0;

    @Column(name = "VALES_10", nullable = false)
    private Integer vales10 = 0;

    @Column(name = "VALES_20", nullable = false)
    private Integer vales20 = 0;

    @Column(name = "TOTAL", nullable = false, precision = 10, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    /** Unicas denominaciones de vales fisicos: 5, 10 y 20. */
    public static BigDecimal totalDe(int vales5, int vales10, int vales20) {
        return BigDecimal.valueOf(5L * vales5 + 10L * vales10 + 20L * vales20).setScale(2);
    }
}
