package ApiFleetManager.FleetManager.Gasolinera.Repository;

import ApiFleetManager.FleetManager.Gasolinera.Entity.GasolineraEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GasolineraRepository extends JpaRepository<GasolineraEntity, Integer> {

    @EntityGraph(attributePaths = {"usuarioCreo"})
    List<GasolineraEntity> findAllByOrderByNombreAsc();

    @EntityGraph(attributePaths = {"usuarioCreo"})
    Optional<GasolineraEntity> findById(Integer id);

    /** Misma gasolinera = mismo nombre y misma direccion (sin distinguir mayusculas; direccion vacia = vacia). */
    @Query("SELECT g FROM GasolineraEntity g WHERE LOWER(g.nombre) = LOWER(:nombre) " +
           "AND LOWER(COALESCE(g.direccion, '')) = LOWER(COALESCE(:direccion, ''))")
    List<GasolineraEntity> findDuplicadas(@Param("nombre") String nombre, @Param("direccion") String direccion);

    /** Cargas de combustible que usan la gasolinera. */
    @Query("SELECT COUNT(c) FROM CombustibleEntity c WHERE c.gasolinera.idGasolinera = :id")
    long contarCargas(@Param("id") Integer id);

    @Query("SELECT c.gasolinera.idGasolinera, COUNT(c) FROM CombustibleEntity c " +
           "WHERE c.gasolinera IS NOT NULL GROUP BY c.gasolinera.idGasolinera")
    List<Object[]> contarCargasPorGasolinera();
}
