package ApiFleetManager.FleetManager.Credito.Repository;

import ApiFleetManager.FleetManager.Asignacionvehiculo.Entity.AsignacionvehiculoEntity;
import ApiFleetManager.FleetManager.Credito.Entity.CreditoEntity;
import ApiFleetManager.FleetManager.Vehiculo.Entity.VehiculoEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;

@Repository
public interface CreditoRepository extends JpaRepository<CreditoEntity, Integer> {

    Optional<CreditoEntity> findByVehiculo_IdVehiculoAndTipoAndPeriodo(Integer idVehiculo, String tipo, String periodo);

    /** Filas de credito de los vehiculos indicados hasta un periodo (YYYY-MM) inclusive. */
    @Query("SELECT c FROM CreditoEntity c LEFT JOIN FETCH c.usuarioActualizo " +
           "WHERE c.tipo = :tipo AND c.periodo <= :periodo AND c.vehiculo.idVehiculo IN :ids")
    List<CreditoEntity> findHastaPeriodoPorVehiculos(@Param("tipo") String tipo,
                                                     @Param("periodo") String periodo,
                                                     @Param("ids") Collection<Integer> ids);

    /** Todas las filas de un tipo hasta un periodo (YYYY-MM) inclusive. */
    @Query("SELECT c FROM CreditoEntity c LEFT JOIN FETCH c.usuarioActualizo " +
           "WHERE c.tipo = :tipo AND c.periodo <= :periodo")
    List<CreditoEntity> findHastaPeriodo(@Param("tipo") String tipo, @Param("periodo") String periodo);

    /** Vehiculos con su tipo/modelo/marca, filtrados por placa, tipo, modelo, marca o conductor actual. */
    @Query(value = "SELECT v FROM VehiculoEntity v JOIN FETCH v.tipo t JOIN FETCH t.modelo m JOIN FETCH m.marca ma " +
                   "WHERE LOWER(v.placa) LIKE :q OR LOWER(t.nombretipo) LIKE :q OR LOWER(m.nombremodelo) LIKE :q " +
                   "OR LOWER(ma.nombremarca) LIKE :q " +
                   "OR EXISTS (SELECT a.idAsignacion FROM AsignacionvehiculoEntity a " +
                   "           WHERE a.vehiculo = v AND a.observaciones = 'CONDUCTOR_ACTUAL' " +
                   "           AND LOWER(CONCAT(a.usuario.nombre, ' ', a.usuario.apellido)) LIKE :q)",
           countQuery = "SELECT COUNT(v) FROM VehiculoEntity v JOIN v.tipo t JOIN t.modelo m JOIN m.marca ma " +
                        "WHERE LOWER(v.placa) LIKE :q OR LOWER(t.nombretipo) LIKE :q OR LOWER(m.nombremodelo) LIKE :q " +
                        "OR LOWER(ma.nombremarca) LIKE :q " +
                        "OR EXISTS (SELECT a.idAsignacion FROM AsignacionvehiculoEntity a " +
                        "           WHERE a.vehiculo = v AND a.observaciones = 'CONDUCTOR_ACTUAL' " +
                        "           AND LOWER(CONCAT(a.usuario.nombre, ' ', a.usuario.apellido)) LIKE :q)")
    Page<VehiculoEntity> buscarVehiculos(@Param("q") String q, Pageable pageable);

    /** Todos los vehiculos con tipo, modelo y marca cargados (para resumenes). */
    @Query("SELECT v FROM VehiculoEntity v JOIN FETCH v.tipo t JOIN FETCH t.modelo m JOIN FETCH m.marca")
    List<VehiculoEntity> listarVehiculosConTipo();

    /** Conductor actual de los vehiculos indicados. */
    @Query("SELECT a FROM AsignacionvehiculoEntity a JOIN FETCH a.usuario " +
           "WHERE a.observaciones = 'CONDUCTOR_ACTUAL' AND a.vehiculo.idVehiculo IN :ids ORDER BY a.idAsignacion")
    List<AsignacionvehiculoEntity> findConductoresActuales(@Param("ids") Collection<Integer> ids);

    // ---- Gasto real ------------------------------------------------------

    @Query("SELECT r.vehiculo.idVehiculo, SUM(d.costo) FROM DetallemantenimientoEntity d JOIN d.registroMantenimiento r " +
           "WHERE r.fechaentrada >= :desde AND r.fechaentrada < :hasta AND r.vehiculo.idVehiculo IN :ids " +
           "GROUP BY r.vehiculo.idVehiculo")
    List<Object[]> gastoMantenimientoPorVehiculo(@Param("desde") Date desde, @Param("hasta") Date hasta,
                                                 @Param("ids") Collection<Integer> ids);

    @Query("SELECT c.vehiculo.idVehiculo, SUM(c.costo) FROM CombustibleEntity c " +
           "WHERE c.fechacarga >= :desde AND c.fechacarga < :hasta AND c.estado = 'Aprobado' " +
           "AND c.vehiculo.idVehiculo IN :ids GROUP BY c.vehiculo.idVehiculo")
    List<Object[]> gastoCombustiblePorVehiculo(@Param("desde") Date desde, @Param("hasta") Date hasta,
                                               @Param("ids") Collection<Integer> ids);

    /** Gasto de mantenimiento del rango, de todos los vehiculos. */
    @Query("SELECT r.vehiculo.idVehiculo, SUM(d.costo) FROM DetallemantenimientoEntity d JOIN d.registroMantenimiento r " +
           "WHERE r.fechaentrada >= :desde AND r.fechaentrada < :hasta GROUP BY r.vehiculo.idVehiculo")
    List<Object[]> gastoMantenimientoTodosLosVehiculos(@Param("desde") Date desde, @Param("hasta") Date hasta);

    /** Gasto de combustible aprobado del rango, de todos los vehiculos. */
    @Query("SELECT c.vehiculo.idVehiculo, SUM(c.costo) FROM CombustibleEntity c " +
           "WHERE c.fechacarga >= :desde AND c.fechacarga < :hasta AND c.estado = 'Aprobado' GROUP BY c.vehiculo.idVehiculo")
    List<Object[]> gastoCombustibleTodosLosVehiculos(@Param("desde") Date desde, @Param("hasta") Date hasta);

    @Query("SELECT EXTRACT(MONTH FROM r.fechaentrada), SUM(d.costo) FROM DetallemantenimientoEntity d " +
           "JOIN d.registroMantenimiento r WHERE r.fechaentrada >= :desde AND r.fechaentrada < :hasta " +
           "GROUP BY EXTRACT(MONTH FROM r.fechaentrada)")
    List<Object[]> gastoMantenimientoPorMes(@Param("desde") Date desde, @Param("hasta") Date hasta);

    @Query("SELECT EXTRACT(MONTH FROM c.fechacarga), SUM(c.costo) FROM CombustibleEntity c " +
           "WHERE c.fechacarga >= :desde AND c.fechacarga < :hasta AND c.estado = 'Aprobado' " +
           "GROUP BY EXTRACT(MONTH FROM c.fechacarga)")
    List<Object[]> gastoCombustiblePorMes(@Param("desde") Date desde, @Param("hasta") Date hasta);
}
