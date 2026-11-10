package Api.Cocesna.SolicitudCredito.Repository;

import Api.Cocesna.SolicitudCredito.Entity.SolicitudCreditoEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SolicitudCreditoRepository extends JpaRepository<SolicitudCreditoEntity, Integer> {

    @EntityGraph(attributePaths = {"conductor", "vehiculo", "resolvio"})
    @Query("SELECT s FROM SolicitudCreditoEntity s WHERE (:estado IS NULL OR s.estado = :estado) ORDER BY s.fechaSolicitud DESC")
    List<SolicitudCreditoEntity> listar(@Param("estado") String estado);

    @EntityGraph(attributePaths = {"conductor", "vehiculo", "resolvio"})
    @Query("SELECT s FROM SolicitudCreditoEntity s WHERE s.conductor.idUsuario = :idUsuario ORDER BY s.fechaSolicitud DESC")
    List<SolicitudCreditoEntity> delConductor(@Param("idUsuario") Integer idUsuario);

    long countByEstado(String estado);
}
