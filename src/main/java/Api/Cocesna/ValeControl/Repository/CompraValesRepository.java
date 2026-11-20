package Api.Cocesna.ValeControl.Repository;

import Api.Cocesna.ValeControl.Entity.CompraValesEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CompraValesRepository extends JpaRepository<CompraValesEntity, Integer> {

    @EntityGraph(attributePaths = {"registradaPor"})
    List<CompraValesEntity> findAllByOrderByFechaCompraDescIdCompraDesc();
}
