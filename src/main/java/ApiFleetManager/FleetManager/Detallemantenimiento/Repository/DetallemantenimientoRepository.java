package ApiFleetManager.FleetManager.Detallemantenimiento.Repository;

import ApiFleetManager.FleetManager.Detallemantenimiento.Entity.DetallemantenimientoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface DetallemantenimientoRepository extends JpaRepository<DetallemantenimientoEntity, Integer> {
    @Modifying
    @Query("DELETE FROM DetallemantenimientoEntity d WHERE d.registroMantenimiento.idRegistromantenimiento IN (SELECT r.idRegistromantenimiento FROM RegistromantenimientoEntity r WHERE r.vehiculo.idVehiculo = :idVehiculo)")
    void deleteByVehiculoId(@Param("idVehiculo") Integer idVehiculo);
}
