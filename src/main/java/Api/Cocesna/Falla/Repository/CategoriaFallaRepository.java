package Api.Cocesna.Falla.Repository;

import Api.Cocesna.Falla.Entity.CategoriaFallaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CategoriaFallaRepository extends JpaRepository<CategoriaFallaEntity, Integer> {

    List<CategoriaFallaEntity> findAllByOrderByIdCategoriaAsc();

    boolean existsByClave(String clave);

    java.util.Optional<Api.Cocesna.Falla.Entity.CategoriaFallaEntity> findByClave(String clave);
}
