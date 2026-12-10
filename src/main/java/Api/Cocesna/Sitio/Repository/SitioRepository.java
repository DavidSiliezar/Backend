package Api.Cocesna.Sitio.Repository;

import Api.Cocesna.Sitio.Entity.SitioEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SitioRepository extends JpaRepository<SitioEntity, Integer> {

    List<SitioEntity> findAllByOrderByNombreAsc();

    List<SitioEntity> findByActivoOrderByNombreAsc(Integer activo);

    boolean existsByNombreIgnoreCase(String nombre);

    /** Para encontrar Oficina y Area Tecnica sin depender de su posicion ni de su id. */
    java.util.Optional<SitioEntity> findFirstByHojaReporteIgnoreCaseOrderByIdSitioAsc(String hojaReporte);

    java.util.Optional<SitioEntity> findFirstByNombreIgnoreCaseOrderByIdSitioAsc(String nombre);
}
