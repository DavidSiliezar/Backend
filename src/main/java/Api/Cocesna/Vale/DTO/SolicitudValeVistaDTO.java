package Api.Cocesna.Vale.DTO;

import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

/** Fila de la bandeja de vales (web) y del historial del usuario (app). */
@Data
public class SolicitudValeVistaDTO {
    private Integer idSolicitudVale;
    private Integer idSolicitante;
    private String solicitante;
    private String motivo;
    private String estado;
    private BigDecimal total;
    private List<ValeLineaDTO> lineas;
    private String respuesta;
    private String resueltoPor;
    private Integer idUsuarioEntrega;
    private String entregarA;
    private String firmaUrl;
    private Date fechaSolicitud;
    private Date fechaResolucion;
}
