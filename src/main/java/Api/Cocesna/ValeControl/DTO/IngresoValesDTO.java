package Api.Cocesna.ValeControl.DTO;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Ingreso de vales nuevos. Dos formas: una lista/rangos de codigos en texto ("AC10042 al AC10061, FF300")
 * o un rango por partes (prefijo + desde + hasta, con ancho opcional para rellenar ceros).
 */
@Data
public class IngresoValesDTO {

    @NotNull(message = "Elige la denominacion del vale ($5, $10 o $20)")
    private Integer denominacion;

    @Size(max = 10, message = "El tipo no puede superar 10 caracteres")
    private String tipo;

    private Integer idCompra;

    /** Lista de codigos separados por coma, salto de linea o espacio; admite rangos "X al Y". */
    private String codigos;

    private String prefijo;
    private Long desde;
    private Long hasta;
    /** Digitos minimos del numero (rellena con ceros). 0 o vacio = sin relleno. */
    private Integer ancho;

    @Size(max = 300, message = "Las observaciones no pueden superar 300 caracteres")
    private String observaciones;
}
