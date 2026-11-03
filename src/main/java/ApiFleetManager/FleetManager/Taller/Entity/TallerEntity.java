package ApiFleetManager.FleetManager.Taller.Entity;

import ApiFleetManager.FleetManager.Registromantenimiento.Entity.RegistromantenimientoEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.DynamicInsert;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

@Data
@Entity
@DynamicInsert
@Table(name = "TBL_TALLER")
public class TallerEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_TALLER")
    private Integer idTaller;

    @Column(name = "NOMBRETALLER", nullable = false, length = 50)
    private String nombretaller;

    @Column(name = "DIRECCION", nullable = false, length = 250)
    private String direccion;

    @Column(name = "RESPONSABLE", nullable = false, length = 100)
    private String responsable;

    @Column(name = "TELEFONOTALLER", nullable = false, length = 9)
    private String telefonotaller;

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "taller", fetch = FetchType.LAZY)
    private List<RegistromantenimientoEntity> registrosMantenimiento = new ArrayList<>();
}
