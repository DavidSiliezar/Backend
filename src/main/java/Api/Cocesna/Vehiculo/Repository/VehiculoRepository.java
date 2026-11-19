package Api.Cocesna.Vehiculo.Repository;

import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface VehiculoRepository extends JpaRepository<VehiculoEntity, Integer> {
    
    @EntityGraph(attributePaths = {"tipo", "tipo.modelo", "tipo.modelo.marca", "area"})
    Page<VehiculoEntity> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"tipo", "tipo.modelo", "tipo.modelo.marca", "area"})
    Optional<VehiculoEntity> findById(Integer id);

    @EntityGraph(attributePaths = {"tipo", "tipo.modelo", "tipo.modelo.marca", "area"})
    Optional<VehiculoEntity> findByPlaca(String placa);

    long countByArea_IdArea(Integer idArea);
}
