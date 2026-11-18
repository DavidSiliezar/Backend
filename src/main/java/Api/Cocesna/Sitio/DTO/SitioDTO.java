package Api.Cocesna.Sitio.DTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SitioDTO {

    private Integer idSitio;

    @NotBlank(message = "El nombre del sitio es obligatorio")
    @Size(max = 120, message = "El nombre no puede superar 120 caracteres")
    private String nombre;

    /** true = aparece al elegir destino. */
    private Boolean activo;

    @Pattern(regexp = "^[0-9]{0,20}$", message = "La cuenta contable solo admite numeros (maximo 20)")
    private String cuentaContable;

    @Pattern(regexp = "^[0-9]{0,20}$", message = "El centro de costo solo admite numeros (maximo 20)")
    private String centroCosto;

    @Size(max = 60, message = "La hoja del reporte no puede superar 60 caracteres")
    private String hojaReporte;

    @Min(value = 0, message = "El orden no puede ser negativo")
    @Max(value = 9999, message = "El orden no puede superar 9999")
    private Integer ordenReporte;
}
