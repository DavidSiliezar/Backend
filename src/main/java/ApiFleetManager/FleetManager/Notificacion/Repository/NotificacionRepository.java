package ApiFleetManager.FleetManager.Notificacion.Repository;

import ApiFleetManager.FleetManager.Notificacion.Entity.NotificacionEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificacionRepository extends JpaRepository<NotificacionEntity, Integer> {

    @EntityGraph(attributePaths = {"origen"})
    List<NotificacionEntity> findTop50ByDestino_IdUsuarioOrderByFechaDesc(Integer idUsuario);

    long countByDestino_IdUsuarioAndLeida(Integer idUsuario, Integer leida);

    @Modifying
    @Query("UPDATE NotificacionEntity n SET n.leida = 1 WHERE n.destino.idUsuario = :idUsuario AND n.leida = 0")
    int marcarTodasLeidas(@Param("idUsuario") Integer idUsuario);
}
