package ApiFleetManager.FleetManager.Notificacion.Repository;

import ApiFleetManager.FleetManager.Notificacion.Entity.NotificacionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface NotificacionRepository extends JpaRepository<NotificacionEntity, Integer> {

    Page<NotificacionEntity> findByUsuario_IdUsuarioOrderByFechaCreacionDescIdNotificacionDesc(Integer idUsuario, Pageable pageable);

    long countByUsuario_IdUsuarioAndLeida(Integer idUsuario, Integer leida);

    boolean existsByClaveUnica(String claveUnica);

    Optional<NotificacionEntity> findByIdNotificacionAndUsuario_IdUsuario(Integer id, Integer idUsuario);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE NotificacionEntity n SET n.leida = 1 WHERE n.usuario.idUsuario = :idUsuario AND n.leida = 0")
    int marcarTodasLeidas(@Param("idUsuario") Integer idUsuario);
}
