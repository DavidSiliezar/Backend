package Api.Cocesna.Vehiculo.Entity;

import Api.Cocesna.Registromantenimiento.Entity.RegistromantenimientoEntity;
import Api.Cocesna.Tipo.Entity.TipoEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

@Data
@Entity
@Table(name = "TBL_VEHICULO", indexes = {
    @Index(name = "idx_vehiculo_placa", columnList = "PLACA"),
    @Index(name = "idx_vehiculo_estado", columnList = "ESTADO")
})
public class VehiculoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_VEHICULO")
    private Integer idVehiculo;

    @Column(name = "PLACA", nullable = false, unique = true, length = 15)
    private String placa;

    @Column(name = "ANIO", nullable = false)
    private Integer anio;

    @Column(name = "KILOMETRAJE", nullable = false)
    private Double kilometraje;

    /** Km por galon fijado a mano (opcional). Si es null el rendimiento se calcula con las cargas. */
    @Column(name = "RENDIMIENTO_MANUAL")
    private Double rendimientoManual;

    @Column(name = "NUMEROVIN", nullable = false, unique = true, length = 17)
    private String numerovin;

    @Column(name = "TIPOCOMBUSTIBLE", length = 30)
    private String tipocombustible;

    @Column(name = "ASEGURADORA", length = 100)
    private String aseguradora;

    @Column(name = "POLIZA", length = 100)
    private String poliza;

    @Temporal(TemporalType.DATE)
    @Column(name = "VENCIMIENTOPOLIZA")
    private java.util.Date vencimientoPoliza;


    @Column(name = "ESTADO", nullable = false, length = 30)
    private String estado;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_TIPO", nullable = false)
    private TipoEntity tipo;

    // ---- ficha tecnica (todos opcionales)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_AREA")
    private Api.Cocesna.Area.Entity.AreaEntity area;

    @Column(name = "COLOR", length = 30)
    private String color;

    @Column(name = "NUMERO_MOTOR", length = 40)
    private String numeroMotor;

    @Column(name = "CILINDROS")
    private Integer cilindros;

    /** Litros (por ejemplo 1.9 o 3.0). */
    @Column(name = "CILINDRADA")
    private Double cilindrada;

    /** "Manual" o "Automática". */
    @Column(name = "TRANSMISION", length = 20)
    private String transmision;

    /** "4X2" o "4X4". */
    @Column(name = "TRACCION", length = 5)
    private String traccion;

    /** Por ejemplo "Doble cabina". */
    @Column(name = "CABINA", length = 30)
    private String cabina;

    /** PSI. */
    @Column(name = "PRESION_LLANTAS")
    private Integer presionLlantas;

    @Column(name = "MEDIDA_LLANTAS", length = 30)
    private String medidaLlantas;

    @Temporal(TemporalType.DATE)
    @Column(name = "FECHA_FICHA")
    private java.util.Date fechaFicha;

    @Column(name = "IMAGEN", length = 4000)
    private String imagen;

    @Column(name = "IMAGEN_PUBLIC_ID", length = 4000)
    private String imagenPublicId;

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "vehiculo", fetch = FetchType.LAZY)
    private List<RegistromantenimientoEntity> mantenimientos = new ArrayList<>();
}

