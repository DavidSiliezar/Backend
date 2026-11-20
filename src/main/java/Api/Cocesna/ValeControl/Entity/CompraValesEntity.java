package Api.Cocesna.ValeControl.Entity;

import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;

/** Compra (transferencia) de vales a Puma por trimestre: es la cifra "Menos Transf." del SAP. */
@Data
@Entity
@Table(name = "TBL_COMPRAVALES")
public class CompraValesEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_COMPRA")
    private Integer idCompra;

    @Column(name = "FECHA_COMPRA", nullable = false)
    private LocalDate fechaCompra;

    /** "yyyy-Tn", por ejemplo "2026-T3". */
    @Column(name = "TRIMESTRE", nullable = false, length = 7)
    private String trimestre;

    @Column(name = "MONTO", nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    @Column(name = "REFERENCIA", length = 100)
    private String referencia;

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
