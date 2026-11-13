package Api.Cocesna.Uso.DTO;

import lombok.Data;

import java.util.Date;
import java.util.List;

/** Respuesta: un uso de vehiculo (una fila de la bitacora). */
@Data
public class UsoDTO {

    private Integer idUso;

    private Integer idVehiculo;
    private String placa;

    private Integer idSitio;
    private String sitio;
    private String destinoMision;

    private Integer kmSalida;
    private Date fechaSalida;
    private String nivelCombustibleSalida;
    private String observacionesSalida;
    private String firmaAutorizacionUrl;

    private Integer kmLlegada;
    private Date fechaLlegada;
    private String nivelCombustibleLlegada;
    private String observacionesLlegada;

    /** Kilometros recorridos (llegada - salida); null mientras siga en uso. */
    private Integer kmRecorridos;

    /** EN_USO o CERRADO. */
    private String estado;

    private Integer idUsuarioRegistro;
    private String usuarioRegistro;
    private String usuarioCierre;

    private List<UsoConductorDTO> conductores;
}
