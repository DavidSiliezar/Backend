package Api.Cocesna.Sesion.Repository;

import Api.Cocesna.Sesion.Entity.SesionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Date;

@Repository
public interface SesionRepository extends JpaRepository<SesionEntity, String> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE SesionEntity s SET s.fechaUltimaActividad = :ahora WHERE s.idSesion = :id AND s.activa = 1")
    int actualizarActividad(@Param("id") String id, @Param("ahora") Date ahora);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE SesionEntity s SET s.activa = 0, s.fechaCierre = :ahora, s.motivoCierre = :motivo WHERE s.idSesion = :id AND s.activa = 1")
    int cerrar(@Param("id") String id, @Param("ahora") Date ahora, @Param("motivo") String motivo);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE SesionEntity s SET s.activa = 0, s.fechaCierre = :ahora, s.motivoCierre = 'INACTIVIDAD' WHERE s.activa = 1 AND s.fechaUltimaActividad < :limite")
    int cerrarInactivas(@Param("ahora") Date ahora, @Param("limite") Date limite);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE SesionEntity s SET s.activa = 0, s.fechaCierre = :ahora, s.motivoCierre = 'EXPIRADA' WHERE s.activa = 1 AND s.fechaExpira < :ahora")
    int cerrarExpiradas(@Param("ahora") Date ahora);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM SesionEntity s WHERE s.activa = 0 AND s.fechaCierre < :limite")
    int eliminarCerradasAntesDe(@Param("limite") Date limite);

    long countByIdUsuarioAndActiva(Integer idUsuario, Integer activa);
}
