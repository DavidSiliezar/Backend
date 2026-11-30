package Api.Cocesna.Uso.Repository;

import Api.Cocesna.Uso.Entity.UsoVehiculoEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UsoVehiculoRepository extends JpaRepository<UsoVehiculoEntity, Integer> {

    /** Usos abiertos: conductores en vivo por vehiculo (lista de vehiculos y GPS). */
    @EntityGraph(attributePaths = {"vehiculo", "sitio", "conductores", "conductores.usuario"})
    List<UsoVehiculoEntity> findByEstado(String estado);

    @EntityGraph(attributePaths = {"vehiculo", "sitio", "conductores", "conductores.usuario"})
    Optional<UsoVehiculoEntity> findFirstByVehiculo_IdVehiculoAndEstado(Integer idVehiculo, String estado);

    boolean existsByVehiculo_IdVehiculoAndEstado(Integer idVehiculo, String estado);

    boolean existsBySitio_IdSitio(Integer idSitio);

    /** El usuario es conductor de un uso abierto de ese vehiculo (puede reportar fallas, incidentes y pedir vales). */
    boolean existsByVehiculo_IdVehiculoAndEstadoAndConductores_Usuario_IdUsuario(Integer idVehiculo, String estado, Integer idUsuario);

    /** Historial completo, mas reciente primero (flota chica: el filtrado se hace en el servicio). */
    @EntityGraph(attributePaths = {"vehiculo", "sitio", "conductores", "conductores.usuario"})
    List<UsoVehiculoEntity> findAllByOrderByFechaSalidaDesc();

    /**
     * Historial para los reportes de combustible: solo vehiculo y sitio (sin conductores ni sus usuarios, que el
     * reporte no usa y multiplican las filas). Mismo orden que {@link #findAllByOrderByFechaSalidaDesc()}.
     */
    @EntityGraph(attributePaths = {"vehiculo", "sitio"})
    @org.springframework.data.jpa.repository.Query("SELECT u FROM UsoVehiculoEntity u ORDER BY u.fechaSalida DESC")
    List<UsoVehiculoEntity> paraReportes();

    /** Salidas en las que participo un usuario, mas reciente primero. */
    @EntityGraph(attributePaths = {"vehiculo", "sitio", "conductores", "conductores.usuario"})
    List<UsoVehiculoEntity> findDistinctByConductores_Usuario_IdUsuarioOrderByFechaSalidaDesc(Integer idUsuario);

    /** Uso abierto de un usuario (para mostrar su ficha de vehiculo en la movil). */
    @EntityGraph(attributePaths = {"vehiculo", "sitio", "conductores", "conductores.usuario"})
    Optional<UsoVehiculoEntity> findFirstByConductores_Usuario_IdUsuarioAndEstado(Integer idUsuario, String estado);
}
