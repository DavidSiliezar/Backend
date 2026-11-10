package Api.Cocesna.Vehiculo.Entity;

import Api.Cocesna.Asignacionvehiculo.Entity.AsignacionvehiculoEntity;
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

    @Column(name = "IMAGEN", length = 4000)
    private String imagen;

    @Column(name = "IMAGEN_PUBLIC_ID", length = 4000)
    private String imagenPublicId;

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "vehiculo", fetch = FetchType.LAZY)
    private List<AsignacionvehiculoEntity> asignaciones = new ArrayList<>();

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "vehiculo", fetch = FetchType.LAZY)
    private List<RegistromantenimientoEntity> mantenimientos = new ArrayList<>();
}

