package Api.Cocesna.Uso.DTO;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/** Peticion para registrar la salida de un vehiculo. */
@Data
public class UsoSalidaDTO {

    @NotNull(message = "Debes elegir un vehículo")
    private Integer idVehiculo;

    /** Sitio elegido. Se omite cuando {@code otroDestino} es true. */
    private Integer idSitio;

    /**
     * true = "Otro destino (fuera de los sitios)": el destino va como texto libre en {@code destinoMision} (por ejemplo
     * "Frontera") y el sitio lo pone el servidor segun el tipo de personal del conductor principal.
     */
    private Boolean otroDestino;

    @Size(max = 300, message = "El destino o misión no puede superar 300 caracteres")
    private String destinoMision;

    @NotNull(message = "El kilometraje de salida es obligatorio")
    @Min(value = 0, message = "El kilometraje no puede ser negativo")
    private Integer kmSalida;

    /** E, 1/4, 1/2, 3/4 o F. */
    @NotBlank(message = "El nivel de combustible es obligatorio")
    private String nivelCombustible;

    @Size(max = 500, message = "Las observaciones no pueden superar 500 caracteres")
    private String observaciones;

    /** Opcional: firma de autorizacion (PNG en base64). */
    private String firmaAutorizacionBase64;

    /**
     * Conductores. El usuario autenticado siempre es el principal: si no viene en la lista se agrega.
     * Cada conductor lleva sus iniciales; el principal debe llevar firma.
     */
    private List<UsoConductorDTO> conductores;
}
