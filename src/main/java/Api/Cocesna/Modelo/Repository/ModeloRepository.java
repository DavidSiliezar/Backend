package Api.Cocesna.Modelo.Repository;

import Api.Cocesna.Modelo.Entity.ModeloEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ModeloRepository extends JpaRepository<ModeloEntity, Integer> {
    List<ModeloEntity> findByNombremodelo(String nombremodelo);
}
