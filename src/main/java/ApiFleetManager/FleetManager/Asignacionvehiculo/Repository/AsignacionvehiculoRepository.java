package ApiFleetManager.FleetManager.Asignacionvehiculo.Repository;

import ApiFleetManager.FleetManager.Asignacionvehiculo.Entity.AsignacionvehiculoEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AsignacionvehiculoRepository extends JpaRepository<AsignacionvehiculoEntity, Integer> {
    
    @EntityGraph(attributePaths = {"vehiculo", "usuario"})
    Page<AsignacionvehiculoEntity> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"vehiculo", "usuario"})
    Optional<AsignacionvehiculoEntity> findById(Integer id);

    @EntityGraph(attributePaths = {"vehiculo", "usuario"})
    @Query("SELECT a FROM AsignacionvehiculoEntity a WHERE a.usuario.idUsuario = :idUsuario ORDER BY a.idAsignacion DESC")
    List<AsignacionvehiculoEntity> findByUsuarioId(@Param("idUsuario") Integer idUsuario);

    @EntityGraph(attributePaths = {"vehiculo", "usuario", "usuario.rol"})
    @Query("SELECT a FROM AsignacionvehiculoEntity a WHERE a.vehiculo.idVehiculo = :idVehiculo ORDER BY a.idAsignacion DESC")
    List<AsignacionvehiculoEntity> findByVehiculoId(@Param("idVehiculo") Integer idVehiculo);

    @Modifying
    @Query("DELETE FROM AsignacionvehiculoEntity a WHERE a.vehiculo.idVehiculo = :idVehiculo")
    void deleteByVehiculoId(@Param("idVehiculo") Integer idVehiculo);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM AsignacionvehiculoEntity a WHERE a.usuario.idUsuario = :idUsuario")
    void deleteByUsuarioId(@Param("idUsuario") Integer idUsuario);
}
