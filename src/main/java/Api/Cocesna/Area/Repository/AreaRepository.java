package Api.Cocesna.Area.Repository;

import Api.Cocesna.Area.Entity.AreaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AreaRepository extends JpaRepository<AreaEntity, Integer> {

    List<AreaEntity> findAllByOrderByNombreAsc();

    List<AreaEntity> findByActivoOrderByNombreAsc(Integer activo);

    boolean existsByNombreIgnoreCase(String nombre);
}
