package ApiFleetManager.FleetManager.Registromantenimiento.Repository;

import ApiFleetManager.FleetManager.Registromantenimiento.Entity.RegistromantenimientoEntity;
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
public interface RegistromantenimientoRepository extends JpaRepository<RegistromantenimientoEntity, Integer> {
    
    @EntityGraph(attributePaths = {"estadoMantenimiento", "prioridad", "vehiculo", "taller", "tipoMantenimiento", "responsable"})
    Page<RegistromantenimientoEntity> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"estadoMantenimiento", "prioridad", "vehiculo", "taller", "tipoMantenimiento", "responsable"})
    Optional<RegistromantenimientoEntity> findById(Integer id);

    @Modifying
    @Query("DELETE FROM RegistromantenimientoEntity r WHERE r.vehiculo.idVehiculo = :idVehiculo")
    void deleteByVehiculoId(@Param("idVehiculo") Integer idVehiculo);

    @Query("SELECT COUNT(r) FROM RegistromantenimientoEntity r " +
           "WHERE (LOWER(r.tipoMantenimiento.nombretipom) LIKE '%correctivo%' OR r.tipoMantenimiento.idTipomantenimiento = 2) " +
           "AND (LOWER(r.estadoMantenimiento.nombreestado) LIKE '%completad%' OR r.estadoMantenimiento.idEstadomantenimiento = 3) " +
           "AND COALESCE(r.fechasalida, r.fechaentrada) BETWEEN :fechaInicio AND :fechaFin")
    long countCompletadasCorrectivoEntreFechas(@Param("fechaInicio") java.util.Date fechaInicio, @Param("fechaFin") java.util.Date fechaFin);

    @Query("SELECT COUNT(r) FROM RegistromantenimientoEntity r " +
           "WHERE (LOWER(r.tipoMantenimiento.nombretipom) LIKE '%correctivo%' OR r.tipoMantenimiento.idTipomantenimiento = 2) " +
           "AND (LOWER(r.estadoMantenimiento.nombreestado) LIKE '%completad%' OR r.estadoMantenimiento.idEstadomantenimiento = 3)")
    long countCompletadasCorrectivoTotal();

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE RegistromantenimientoEntity r SET r.accidente = null WHERE r.accidente.idAccidente IN (SELECT a.idAccidente FROM AccidenteEntity a WHERE a.asignacion.usuario.idUsuario = :idUsuario)")
    void desvincularAccidentesPorUsuarioId(@Param("idUsuario") Integer idUsuario);
}
