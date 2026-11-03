package ApiFleetManager.FleetManager.Tipo.Entity;

import ApiFleetManager.FleetManager.Modelo.Entity.ModeloEntity;
import ApiFleetManager.FleetManager.Vehiculo.Entity.VehiculoEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

@Data
@Entity
@Table(name = "TBL_TIPO")
public class TipoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_TIPO")
    private Integer idTipo;

    @Column(name = "NOMBRETIPO", nullable = false, length = 50)
    private String nombretipo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_MODELO", nullable = false)
    private ModeloEntity modelo;

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "tipo", fetch = FetchType.LAZY)
    private List<VehiculoEntity> vehiculos = new ArrayList<>();
}
