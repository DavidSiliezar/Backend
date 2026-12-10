package Api.Cocesna.ReporteCombustible.DTO;

import java.time.LocalDate;
import java.util.List;

/** Contenedor de las respuestas de los reportes de combustible (medicion, hojas por sitio, cuadre y rendimiento). */
public final class ReporteCombustibleDTO {

    private ReporteCombustibleDTO() {}

    /** Una factura dentro de la hoja de medicion de un vehiculo. */
    public record FilaMedicion(Integer idFactura, String numeroFactura, LocalDate fecha, Double valorCupones,
                               Double precioGalon, Double fovial, Double cotrans, Double galones,
                               Double precioConImpuestos, Double kmInicio, Double kmFinal, Double kmTotal,
                               Double rendimiento, boolean kmCompletos, boolean parcial) {}

    public record MedicionVehiculo(Integer idVehiculo, String placa, List<FilaMedicion> filas, Double totalCupones,
                                   Double totalFovial, Double totalCotrans, Double totalGalones, Double totalKm,
                                   Double rendimiento, Double rendimientoManual, Double rendimientoUsado,
                                   Double precioPorGalon) {}

    public record Medicion(String mes, List<MedicionVehiculo> vehiculos) {}

    /** Un viaje valorado dentro de la hoja de un sitio. */
    public record FilaSitio(LocalDate fecha, String placa, Double kmRecorridos, Double rendimiento, Double galones,
                            Double precioGalon, Double valor, boolean sinRendimiento, Integer kmSalida,
                            Integer kmLlegada) {}

    public record SitioReporte(Integer idSitio, String nombre, String cuentaContable, String centroCosto,
                               List<FilaSitio> filas, Double total) {}

    /** Una hoja del Excel (puede reunir varios sitios, como Torre y DVOR). */
    public record HojaSitios(String hoja, List<SitioReporte> sitios, Double total) {}

    public record LineaLiquidacion(Integer idSitio, String sitio, String centroCosto, Double monto) {}

    public record LineaSap(int numero, Integer idSitio, String nombre, String cuentaContable, String centroCosto, Double valor,
                           String tipo) {}

    public record Sitios(String mes, List<HojaSitios> hojas, List<LineaLiquidacion> liquidacion,
                         List<LineaSap> sap, String cuentaHaber, Double totalHaber, List<String> advertencias) {}

    /** Una factura de planta (sitio) dentro del reporte de plantas. */
    public record FilaPlanta(Integer idFactura, String numeroFactura, LocalDate fecha, String tipoCombustible,
                             Double galones, Double precioGalon, Double fovial, Double cotrans, Double total, String cupones) {}

    /** Facturas de una planta (sitio) que se liquidan en el mes. */
    public record PlantaReporte(Integer idSitio, String nombre, String cuentaContable, String centroCosto, String hojaReporte,
                                List<FilaPlanta> facturas, Double galones, Double total) {}

    public record Plantas(String mes, List<PlantaReporte> plantas, Double total) {}

    public record FilaCuadre(Integer idVehiculo, String placa, Double kmSalidas, Double kmCargas, Double diferenciaKm,
                             Double toleranciaKm, String estado, int cargas, int facturas,
                             List<String> facturasSinKmFinal, Double kmPendientes, Double valorPendiente) {}

    /** Un viaje con sus niveles de combustible (texto tal como se guardo). Solo consulta: no se calculan galones con ellos. */
    public record ViajeNivel(java.time.LocalDate fecha, Integer kmSalida, Integer kmLlegada, String nivelSalida, String nivelLlegada,
                             Integer idUso, Integer idSitio, String sitio, String destino) {}

    public record FilaNiveles(Integer idVehiculo, String placa, List<ViajeNivel> viajes) {}

    public record FilaRendimiento(Integer idVehiculo, String placa, Double km, Double galones, Double rendimiento,
                                  boolean manual) {}
}
