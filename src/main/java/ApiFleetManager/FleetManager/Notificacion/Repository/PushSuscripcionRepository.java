package ApiFleetManager.FleetManager.Notificacion.Repository;

import ApiFleetManager.FleetManager.Notificacion.Entity.PushSuscripcionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PushSuscripcionRepository extends JpaRepository<PushSuscripcionEntity, Integer> {

    List<PushSuscripcionEntity> findByUsuario_IdUsuario(Integer idUsuario);

    Optional<PushSuscripcionEntity> findByEndpoint(String endpoint);

    void deleteByEndpointAndUsuario_IdUsuario(String endpoint, Integer idUsuario);
}
