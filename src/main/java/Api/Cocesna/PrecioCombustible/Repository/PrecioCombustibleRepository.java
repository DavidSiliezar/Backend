package Api.Cocesna.PrecioCombustible.Repository;

import Api.Cocesna.PrecioCombustible.Entity.PrecioCombustibleEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrecioCombustibleRepository extends JpaRepository<PrecioCombustibleEntity, String> {
}
