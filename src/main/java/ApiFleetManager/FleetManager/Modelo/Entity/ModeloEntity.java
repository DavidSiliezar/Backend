package ApiFleetManager.FleetManager.Modelo.Entity;

import ApiFleetManager.FleetManager.Marca.Entity.MarcaEntity;
import ApiFleetManager.FleetManager.Tipo.Entity.TipoEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

@Data
@Entity
@Table(name = "TBL_MODELO")
public class ModeloEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_MODELO")
    private Integer idModelo;

    @Column(name = "NOMBREMODELO", nullable = false, length = 50)
    private String nombremodelo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_MARCA", nullable = false)
    private MarcaEntity marca;

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "modelo", fetch = FetchType.LAZY)
    private List<TipoEntity> tipos = new ArrayList<>();
}
