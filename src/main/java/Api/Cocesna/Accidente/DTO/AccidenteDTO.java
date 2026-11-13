package Api.Cocesna.Accidente.DTO;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Date;

@Data
public class AccidenteDTO {

    private Integer idAccidente;

    @NotNull(message = "La fecha del accidente es obligatoria")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date fechaaccidente;

    @NotBlank(message = "El lugar del accidente es obligatorio")
    @Size(max = 200, message = "El lugar no puede superar 200 caracteres")
    private String lugar;

    @Size(max = 500, message = "La descripción no puede superar 500 caracteres")
    private String descripcion;

    @Size(max = 250, message = "La URL de la imagen no puede superar 250 caracteres")
    private String imagen;
    private String imagenPublicId;

    @NotBlank(message = "La gravedad es obligatoria")
    @Size(max = 50, message = "La gravedad no puede superar 50 caracteres")
    private String gravedad;

    @NotBlank(message = "La aseguradora es obligatoria")
    @Size(max = 100, message = "La aseguradora no puede superar 100 caracteres")
    private String aseguradora;

    @NotBlank(message = "El número de póliza es obligatorio")
    @Size(max = 100, message = "La póliza no puede superar 100 caracteres")
    private String poliza;

    @NotBlank(message = "El estado es obligatorio")
    @Size(max = 50, message = "El estado no puede superar 50 caracteres")
    private String estado;

    /** Legado: ya no es obligatoria. Se reemplaza por fkVehiculo y fkUsuario. */
    private Integer fkAsignacion;

    /** Vehiculo y conductor del accidente. En respuestas vienen enriquecidos. */
    private Integer fkUsuario;
    private Integer fkVehiculo;

    /** El accidente debe llevar su vehiculo (directo) o, en clientes antiguos, la asignacion. */
    @com.fasterxml.jackson.annotation.JsonIgnore
    @jakarta.validation.constraints.AssertTrue(message = "Debes indicar el vehículo del accidente")
    public boolean isVehiculoIndicado() {
        return fkVehiculo != null || fkAsignacion != null;
    }

    // Campos enriquecidos de solo lectura
    private String placaVehiculo;
    private String nombreConductor;
    private String correoConductor;
    private String telefonoConductor;
    private String duiConductor;
    private String carnetConductor;
    private String paisConductor;
    private String imagenConductor;
    private Boolean conductorActivo;
}
