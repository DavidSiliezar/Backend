package Api.Cocesna.Accidente.Repository;

import Api.Cocesna.Accidente.Entity.AccidenteEntity;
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
public interface AccidenteRepository extends JpaRepository<AccidenteEntity, Integer> {
    
    @EntityGraph(attributePaths = {"asignacion", "asignacion.vehiculo", "asignacion.usuario", "vehiculo", "usuario"})
    Page<AccidenteEntity> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"asignacion", "asignacion.vehiculo", "asignacion.usuario", "vehiculo", "usuario"})
    Optional<AccidenteEntity> findById(Integer id);

    @Modifying
    @Query("DELETE FROM AccidenteEntity a WHERE a.vehiculo.idVehiculo = :idVehiculo OR a.asignacion.idAsignacion IN (SELECT asig.idAsignacion FROM AsignacionvehiculoEntity asig WHERE asig.vehiculo.idVehiculo = :idVehiculo)")
    void deleteByVehiculoId(@Param("idVehiculo") Integer idVehiculo);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM AccidenteEntity a WHERE a.usuario.idUsuario = :idUsuario OR a.asignacion.idAsignacion IN (SELECT asig.idAsignacion FROM AsignacionvehiculoEntity asig WHERE asig.usuario.idUsuario = :idUsuario)")
    void deleteByUsuarioId(@Param("idUsuario") Integer idUsuario);

    boolean existsByPoliza(String poliza);
    Optional<AccidenteEntity> findByPoliza(String poliza);
}
