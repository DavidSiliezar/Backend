package Api.Cocesna.SolicitudCredito.DTO;

import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/** Fila de la bandeja de solicitudes de credito (web) y del historial del conductor (app). */
@Data
public class SolicitudCreditoVistaDTO {
    private Integer idSolicitud;
    private Integer idConductor;
    private String conductor;
    private String correoConductor;
    private Integer idVehiculo;
    private String placa;
    private String tipoCombustibleVehiculo;
    private BigDecimal monto;
    private BigDecimal galones;
    private String motivo;
    private String estado;
    private BigDecimal montoAprobado;
    private BigDecimal disponibleActual;
    private BigDecimal montoSugerido;
    private String respuesta;
    private String resueltoPor;
    private Date fechaSolicitud;
    private Date fechaResolucion;
}
