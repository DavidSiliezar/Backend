package ApiFleetManager.FleetManager.Estadomantenimiento.Repository;

import ApiFleetManager.FleetManager.Estadomantenimiento.Entity.EstadomantenimientoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface EstadomantenimientoRepository extends JpaRepository<EstadomantenimientoEntity, Integer> {
    Optional<EstadomantenimientoEntity> findByNombreestado(String nombreestado);
}
