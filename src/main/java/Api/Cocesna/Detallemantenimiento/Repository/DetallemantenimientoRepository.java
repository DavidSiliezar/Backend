package Api.Cocesna.Detallemantenimiento.Repository;

import Api.Cocesna.Detallemantenimiento.Entity.DetallemantenimientoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface DetallemantenimientoRepository extends JpaRepository<DetallemantenimientoEntity, Integer> {
    @Query("SELECT d FROM DetallemantenimientoEntity d WHERE d.registroMantenimiento.idRegistromantenimiento = :idRegistro")
    List<DetallemantenimientoEntity> listarPorRegistro(@Param("idRegistro") Integer idRegistro);

    @Modifying
    @Query("DELETE FROM DetallemantenimientoEntity d WHERE d.registroMantenimiento.idRegistromantenimiento IN (SELECT r.idRegistromantenimiento FROM RegistromantenimientoEntity r WHERE r.vehiculo.idVehiculo = :idVehiculo)")
    void deleteByVehiculoId(@Param("idVehiculo") Integer idVehiculo);
}
