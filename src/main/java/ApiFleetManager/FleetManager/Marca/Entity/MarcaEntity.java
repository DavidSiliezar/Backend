package ApiFleetManager.FleetManager.Marca.Entity;

import ApiFleetManager.FleetManager.Modelo.Entity.ModeloEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

@Data
@Entity
@Table(name = "TBL_MARCA")
public class MarcaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_MARCA")
    private Integer idMarca;

    @Column(name = "NOMBREMARCA", nullable = false, unique = true, length = 50)
    private String nombremarca;

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "marca", fetch = FetchType.LAZY)
    private List<ModeloEntity> modelos = new ArrayList<>();
}
