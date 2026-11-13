package Api.Cocesna.Cotizacion.Entity;

import Api.Cocesna.Registromantenimiento.Entity.RegistromantenimientoEntity;
import Api.Cocesna.Taller.Entity.TallerEntity;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.math.BigDecimal;
import java.util.Date;

/**
 * Cotizacion de un taller para un mantenimiento. Se cotiza con varios talleres y se elige uno (normalmente el mas
 * barato; si no lo es, se guarda el motivo). Un taller cotiza una sola vez por mantenimiento.
 */
@Data
@Entity
@Table(name = "TBL_COTIZACION")
public class CotizacionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_COTIZACION")
    private Integer idCotizacion;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "FK_REGISTROMANTENIMIENTO", nullable = false)
    private RegistromantenimientoEntity registro;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "FK_TALLER", nullable = false)
    private TallerEntity taller;

    @Column(name = "MONTO", nullable = false, precision = 10, scale = 2)
    private BigDecimal monto;

    @Column(name = "DESCRIPCION", length = 300)
    private String descripcion;

    /** 1 = cotizacion elegida para el mantenimiento. */
    @Column(name = "ELEGIDA", nullable = false)
    private Integer elegida = 0;

    /** Por que se eligio (obligatorio si no es la mas barata). */
    @Column(name = "MOTIVO_ELECCION", length = 300)
    private String motivoEleccion;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_USUARIO_REGISTRA")
    private UsuarioEntity registradoPor;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_REGISTRO", nullable = false)
    private Date fechaRegistro = new Date();
}
