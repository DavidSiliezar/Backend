package Api.Cocesna.Prioridadmantenimiento.Repository;

import Api.Cocesna.Prioridadmantenimiento.Entity.PrioridadmantenimientoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PrioridadmantenimientoRepository extends JpaRepository<PrioridadmantenimientoEntity, Integer> {
    Optional<PrioridadmantenimientoEntity> findByNombreprioridad(String nombreprioridad);
}
