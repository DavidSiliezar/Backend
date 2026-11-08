package Api.Cocesna.Estadomantenimiento.Entity;

import Api.Cocesna.Registromantenimiento.Entity.RegistromantenimientoEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

@Data
@Entity
@Table(name = "TBL_ESTADOMANTENIMIENTO")
public class EstadomantenimientoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_ESTADOMANTENIMIENTO")
    private Integer idEstadomantenimiento;

    @Column(name = "NOMBREESTADO", nullable = false, unique = true, length = 30)
    private String nombreestado;

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "estadoMantenimiento", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<RegistromantenimientoEntity> registros = new ArrayList<>();
}
