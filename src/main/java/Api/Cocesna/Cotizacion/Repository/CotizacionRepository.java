package Api.Cocesna.Cotizacion.Repository;

import Api.Cocesna.Cotizacion.Entity.CotizacionEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CotizacionRepository extends JpaRepository<CotizacionEntity, Integer> {

    @EntityGraph(attributePaths = {"taller", "registradoPor"})
    @Query("SELECT c FROM CotizacionEntity c WHERE c.registro.idRegistromantenimiento = :idRegistro ORDER BY c.monto ASC, c.idCotizacion ASC")
    List<CotizacionEntity> delRegistro(@Param("idRegistro") Integer idRegistro);

    boolean existsByRegistro_IdRegistromantenimientoAndTaller_IdTaller(Integer idRegistro, Integer idTaller);
}
