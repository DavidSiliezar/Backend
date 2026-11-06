package ApiFleetManager.FleetManager.Falla.Repository;

import ApiFleetManager.FleetManager.Falla.Entity.FallaEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface FallaRepository extends JpaRepository<FallaEntity, Integer>, JpaSpecificationExecutor<FallaEntity> {

    // Se cargan juntos vehículo (con marca y modelo), conductor y responsable: el listado trae hasta 1000 filas
    // y sin esto cada fila dispararía varias consultas adicionales.
    @Override
    @EntityGraph(attributePaths = {"vehiculo", "vehiculo.tipo", "vehiculo.tipo.modelo", "vehiculo.tipo.modelo.marca", "usuario", "responsable"})
    Page<FallaEntity> findAll(Specification<FallaEntity> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"vehiculo", "vehiculo.tipo", "vehiculo.tipo.modelo", "vehiculo.tipo.modelo.marca", "usuario", "responsable"})
    Optional<FallaEntity> findById(Integer id);

    @EntityGraph(attributePaths = {"vehiculo", "vehiculo.tipo", "vehiculo.tipo.modelo", "vehiculo.tipo.modelo.marca", "usuario", "responsable"})
    @Query("SELECT f FROM FallaEntity f WHERE f.usuario.idUsuario = :idUsuario ORDER BY f.fechaReporte DESC, f.idFalla DESC")
    List<FallaEntity> findByUsuarioId(@Param("idUsuario") Integer idUsuario);

    long countByEstado(String estado);

    /** Cuántas fallas usan una categoría (una categoría en uso no se puede eliminar). */
    long countByCategoria(String categoria);

    long countByEstadoInAndGravedadIn(Collection<String> estados, Collection<String> gravedades);
}
