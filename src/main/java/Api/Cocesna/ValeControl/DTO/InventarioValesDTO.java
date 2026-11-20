package Api.Cocesna.ValeControl.DTO;

import java.math.BigDecimal;
import java.util.List;

/** Inventario digital de vales: por denominacion y estado, con el valor en dolares de los disponibles. */
public record InventarioValesDTO(List<FilaInventario> filas, int totalDisponibles, BigDecimal valorDisponible) {

    public record FilaInventario(int denominacion, int disponibles, int asignados, int usados, int anulados, BigDecimal valorDisponible) {}
}
