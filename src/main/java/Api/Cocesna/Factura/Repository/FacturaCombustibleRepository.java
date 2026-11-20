package Api.Cocesna.Factura.Repository;

import Api.Cocesna.Factura.Entity.FacturaCombustibleEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface FacturaCombustibleRepository extends JpaRepository<FacturaCombustibleEntity, Integer> {

    /** LEFT JOIN: las facturas de planta no tienen vehiculo y no deben desaparecer del listado. */
    @EntityGraph(attributePaths = {"vehiculo", "sitio", "registradaPor"})
    @Query("SELECT f FROM FacturaCombustibleEntity f LEFT JOIN f.vehiculo v WHERE (:vehiculo IS NULL OR v.idVehiculo = :vehiculo) "
            + "AND (:desde IS NULL OR f.fechaEmision >= :desde) AND (:hasta IS NULL OR f.fechaEmision <= :hasta) "
            + "ORDER BY f.fechaEmision DESC, f.idFactura DESC")
    List<FacturaCombustibleEntity> filtrar(@Param("vehiculo") Integer idVehiculo,
                                           @Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    @EntityGraph(attributePaths = {"vehiculo", "sitio", "registradaPor"})
    Optional<FacturaCombustibleEntity> findById(Integer id);

    boolean existsByNumeroFacturaIgnoreCase(String numeroFactura);

    Optional<FacturaCombustibleEntity> findByNumeroFacturaIgnoreCase(String numeroFactura);

    /** Factura mas reciente de la placa que tenga kilometraje final (para sugerir el km inicial de la siguiente). */
    Optional<FacturaCombustibleEntity> findFirstByVehiculo_IdVehiculoAndKmFinalIsNotNullOrderByFechaEmisionDescIdFacturaDesc(Integer idVehiculo);
}
