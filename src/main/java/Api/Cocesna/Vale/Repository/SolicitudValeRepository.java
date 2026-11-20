package Api.Cocesna.Vale.Repository;

import Api.Cocesna.Vale.Entity.SolicitudValeEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SolicitudValeRepository extends JpaRepository<SolicitudValeEntity, Integer> {

    /** Total de las solicitudes de vales aprobadas con fecha de resolucion (o de solicitud) dentro de [desde, hasta). */
    @Query("SELECT COALESCE(SUM(s.total), 0) FROM SolicitudValeEntity s WHERE s.estado = 'Aprobada' "
            + "AND COALESCE(s.fechaResolucion, s.fechaSolicitud) >= :desde AND COALESCE(s.fechaResolucion, s.fechaSolicitud) < :hasta")
    java.math.BigDecimal aprobadoEntre(@Param("desde") java.util.Date desde, @Param("hasta") java.util.Date hasta);

    @EntityGraph(attributePaths = {"solicitante", "resolvio", "entregarA", "detalles", "detalles.vehiculo"})
    @Query("SELECT DISTINCT s FROM SolicitudValeEntity s WHERE (:estado IS NULL OR s.estado = :estado) ORDER BY s.fechaSolicitud DESC")
    List<SolicitudValeEntity> listar(@Param("estado") String estado);

    @EntityGraph(attributePaths = {"solicitante", "resolvio", "entregarA", "detalles", "detalles.vehiculo"})
    @Query("SELECT DISTINCT s FROM SolicitudValeEntity s WHERE s.solicitante.idUsuario = :idUsuario OR s.entregarA.idUsuario = :idUsuario ORDER BY s.fechaSolicitud DESC")
    List<SolicitudValeEntity> delUsuario(@Param("idUsuario") Integer idUsuario);

    long countByEstado(String estado);

    /** Total en $ de vales aprobados para una placa. */
    @Query("SELECT COALESCE(SUM(d.total), 0) FROM SolicitudValeDetalleEntity d WHERE d.vehiculo.idVehiculo = :id AND d.solicitud.estado = 'Aprobada'")
    java.math.BigDecimal aprobadoPorVehiculo(@Param("id") Integer idVehiculo);

    /** Fecha desde la que cuentan las cargas contra los vales de la placa. */
    @Query("SELECT MIN(COALESCE(d.solicitud.fechaResolucion, d.solicitud.fechaSolicitud)) FROM SolicitudValeDetalleEntity d WHERE d.vehiculo.idVehiculo = :id AND d.solicitud.estado = 'Aprobada'")
    java.util.Date primeraAprobacion(@Param("id") Integer idVehiculo);
}
