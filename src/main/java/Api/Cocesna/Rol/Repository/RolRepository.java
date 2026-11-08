package Api.Cocesna.Rol.Repository;

import Api.Cocesna.Rol.Entity.RolEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RolRepository extends JpaRepository<RolEntity, Integer> {
    List<RolEntity> findByNombrerol(String nombrerol);
}
