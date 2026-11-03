package ApiFleetManager.FleetManager.Tipomantenimiento.Entity;

import ApiFleetManager.FleetManager.Registromantenimiento.Entity.RegistromantenimientoEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

@Data
@Entity
@Table(name = "TBL_TIPOMANTENIMIENTO")
public class TipomantenimientoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_TIPOMANTENIMIENTO")
    private Integer idTipomantenimiento;

    @Column(name = "NOMBRETIPOM", nullable = false, length = 25)
    private String nombretipom;

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "tipoMantenimiento", fetch = FetchType.LAZY)
    private List<RegistromantenimientoEntity> registrosMantenimiento = new ArrayList<>();
}
