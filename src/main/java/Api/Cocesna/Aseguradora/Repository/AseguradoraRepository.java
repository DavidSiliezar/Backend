package Api.Cocesna.Aseguradora.Repository;

import Api.Cocesna.Aseguradora.Entity.AseguradoraEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AseguradoraRepository extends JpaRepository<AseguradoraEntity, Integer> {

    List<AseguradoraEntity> findAllByOrderByNombreAsc();

    Optional<AseguradoraEntity> findByNombreIgnoreCase(String nombre);
}
