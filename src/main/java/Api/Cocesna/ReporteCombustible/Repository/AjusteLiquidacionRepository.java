package Api.Cocesna.ReporteCombustible.Repository;

import Api.Cocesna.ReporteCombustible.Entity.AjusteLiquidacionEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AjusteLiquidacionRepository extends JpaRepository<AjusteLiquidacionEntity, Integer> {

    @EntityGraph(attributePaths = {"vehiculo", "registradoPor"})
    List<AjusteLiquidacionEntity> findByMesOrderByIdAjusteAsc(String mes);

    @EntityGraph(attributePaths = {"vehiculo"})
    Optional<AjusteLiquidacionEntity> findByMesAndVehiculo_IdVehiculo(String mes, Integer idVehiculo);
}
