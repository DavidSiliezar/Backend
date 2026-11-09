package Api.Cocesna.Notificacion.Repository;

import Api.Cocesna.Notificacion.Entity.NotificacionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.Optional;

@Repository
public interface NotificacionRepository extends JpaRepository<NotificacionEntity, Integer> {

    /** Bandeja del usuario (sin las eliminadas): todas. */
    Page<NotificacionEntity> findByUsuario_IdUsuarioAndEliminadaOrderByFechaCreacionDescIdNotificacionDesc(
            Integer idUsuario, Integer eliminada, Pageable pageable);

    /** Bandeja del usuario filtrada por leídas (1) o nuevas (0). */
    Page<NotificacionEntity> findByUsuario_IdUsuarioAndEliminadaAndLeidaOrderByFechaCreacionDescIdNotificacionDesc(
            Integer idUsuario, Integer eliminada, Integer leida, Pageable pageable);

    long countByUsuario_IdUsuarioAndLeidaAndEliminada(Integer idUsuario, Integer leida, Integer eliminada);

    boolean existsByClaveUnica(String claveUnica);

    Optional<NotificacionEntity> findByIdNotificacionAndUsuario_IdUsuarioAndEliminada(Integer id, Integer idUsuario, Integer eliminada);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE NotificacionEntity n SET n.leida = 1 WHERE n.usuario.idUsuario = :idUsuario AND n.leida = 0 AND n.eliminada = 0")
    int marcarTodasLeidas(@Param("idUsuario") Integer idUsuario);

    /** Elimina de la bandeja (borrado lógico) las ya leídas del usuario. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE NotificacionEntity n SET n.eliminada = 1 WHERE n.usuario.idUsuario = :idUsuario AND n.leida = 1 AND n.eliminada = 0")
    int eliminarLeidas(@Param("idUsuario") Integer idUsuario);

    /** Elimina de la bandeja (borrado lógico) todas las del usuario. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE NotificacionEntity n SET n.eliminada = 1, n.leida = 1 WHERE n.usuario.idUsuario = :idUsuario AND n.eliminada = 0")
    int eliminarTodas(@Param("idUsuario") Integer idUsuario);

    /** Limpieza: borra de verdad las eliminadas hace tiempo (ya no hay riesgo de reenviar su recordatorio). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM NotificacionEntity n WHERE n.eliminada = 1 AND n.fechaCreacion < :limite")
    int purgarEliminadasAnterioresA(@Param("limite") Date limite);
}
