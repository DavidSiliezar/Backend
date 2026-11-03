package ApiFleetManager.FleetManager.Combustible.Repository;

import ApiFleetManager.FleetManager.Combustible.Entity.CombustibleEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CombustibleRepository extends JpaRepository<CombustibleEntity, Integer> {
    
    @EntityGraph(attributePaths = {"vehiculo", "usuario"})
    Page<CombustibleEntity> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"vehiculo", "usuario"})
    Optional<CombustibleEntity> findById(Integer id);

    @Modifying
    @Query("DELETE FROM CombustibleEntity c WHERE c.vehiculo.idVehiculo = :idVehiculo")
    void deleteByVehiculoId(@Param("idVehiculo") Integer idVehiculo);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM CombustibleEntity c WHERE c.usuario.idUsuario = :idUsuario")
    void deleteByUsuarioId(@Param("idUsuario") Integer idUsuario);
}
