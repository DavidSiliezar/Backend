package Api.Cocesna.ValeControl.Repository;

import Api.Cocesna.ValeControl.Entity.ValeEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface ValeRepository extends JpaRepository<ValeEntity, Integer> {

    /** Todos los vales con sus relaciones; el filtrado fino se hace en el servicio (el inventario es de unos cientos de filas). */
    @EntityGraph(attributePaths = {"compra", "vehiculo", "sitio", "factura"})
    List<ValeEntity> findAllByOrderByCodigoAsc();

    @EntityGraph(attributePaths = {"compra", "vehiculo", "sitio", "factura"})
    List<ValeEntity> findByIdValeIn(Collection<Integer> ids);

    List<ValeEntity> findByCodigoIn(Collection<String> codigos);

    List<ValeEntity> findByFactura_IdFactura(Integer idFactura);

    long countByCompra_IdCompra(Integer idCompra);

    /** Conteo por denominacion y estado: {denominacion, estado, cantidad}. */
    @Query("SELECT v.denominacion, v.estado, COUNT(v) FROM ValeEntity v GROUP BY v.denominacion, v.estado")
    List<Object[]> conteoPorDenominacionYEstado();

    /** Vales de una compra por estado: {idCompra, estado, cantidad}. */
    @Query("SELECT v.compra.idCompra, v.estado, COUNT(v) FROM ValeEntity v WHERE v.compra IS NOT NULL GROUP BY v.compra.idCompra, v.estado")
    List<Object[]> conteoPorCompraYEstado();
}
