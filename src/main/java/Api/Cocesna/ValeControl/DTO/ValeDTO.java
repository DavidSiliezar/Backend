package Api.Cocesna.ValeControl.DTO;

import lombok.Data;

import java.time.LocalDate;
import java.util.Date;

@Data
public class ValeDTO {
    private Integer idVale;
    private String codigo;
    private Integer denominacion;
    private String tipo;
    private String estado;
    private Integer idCompra;
    private String trimestreCompra;
    private Integer idVehiculo;
    private String placa;
    private Integer idSitio;
    private String nombreSitio;
    private Integer idFactura;
    private String numeroFactura;
    private LocalDate fechaAsignacion;
    private LocalDate fechaUso;
    private String observaciones;
    private Date fechaRegistro;
}
