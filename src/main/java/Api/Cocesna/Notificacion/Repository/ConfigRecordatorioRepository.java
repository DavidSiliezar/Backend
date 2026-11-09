package Api.Cocesna.Notificacion.Repository;

import Api.Cocesna.Notificacion.Entity.ConfigRecordatorioEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ConfigRecordatorioRepository extends JpaRepository<ConfigRecordatorioEntity, String> {
}
