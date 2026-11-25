package Api.Cocesna.ReporteCombustible.DTO;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

/** Respuestas y peticiones del cuadre de liquidacion (objetivo de vales, ajustes de centavos y sugerencias). */
public final class LiquidacionDTO {

    private LiquidacionDTO() {}

    /** Un vehiculo en el cuadre: lo que sale con los datos reales y lo que sale con el ajuste. */
    public record FilaVehiculo(Integer idVehiculo, String placa, Double km, Double rendimientoBase, Double rendimiento,
                               Double precioBase, Double precio, Double valorBase, Double valor, boolean ajustado, Integer idAjuste) {}

    /**
     * Un cambio sugerido a un vehiculo: su rendimiento (km por galon) o su precio por galon (en pasos de centavo).
     * @param tipo "RENDIMIENTO" o "PRECIO"
     */
    public record CambioSugerido(Integer idVehiculo, String placa, String tipo, Double actual, Double sugerido,
                                 Double cambioPorcentaje, Double valorActual, Double valorNuevo) {}

    /** Una opcion para cuadrar: el cambio minimo de uno o dos vehiculos con el que el cuadre llega a 0.00. */
    public record Sugerencia(List<CambioSugerido> cambios, Double totalNuevo, Double diferenciaResidual, boolean cambioGrande) {}

    public record AjusteVista(Integer idAjuste, String mes, Integer idVehiculo, String placa, Double rendimiento, Double precio,
                              String motivo, String registradoPor, Date fecha) {}

    /**
     * @param objetivo        total que debe cuadrar (vales pedidos del mes, o el valor escrito a mano); null si no hay
     * @param objetivoOrigen  "vales" (solicitudes aprobadas), "valesUsados" (cupones ligados a facturas), "manual" o null
     * @param totalVehiculos  suma de las hojas de sitio, ya con los ajustes
     * @param totalPlantas    facturas de plantas que se liquidan en el mes
     * @param diferencia      diferencia contra los vales: objetivo - total (null si no hay objetivo)
     * @param cuadra          true si las diferencias que se pueden calcular (vales y facturas) son menores a medio centavo
     * @param valesUsados     valor de los vales (cupones) ligados a facturas que se liquidan en el mes
     * @param cantidadValesUsados cuantos vales son
     * @param diferenciaVales valesUsados - total liquidado (informativo)
     * @param totalFacturas   suma del total de las facturas que se liquidan en el mes (null si no hay facturas)
     * @param diferenciaFacturas totalFacturas - total liquidado (null si no hay facturas)
     * @param cantidadFacturas cuantas facturas se liquidan en el mes
     */
    public record Cuadre(String mes, Double objetivo, String objetivoOrigen, Double totalVehiculos, Double totalPlantas,
                         Double total, Double diferencia, boolean cuadra, List<FilaVehiculo> vehiculos,
                         List<Sugerencia> sugerencias, List<AjusteVista> ajustes,
                         Double valesUsados, long cantidadValesUsados, Double diferenciaVales,
                         Double totalFacturas, Double diferenciaFacturas, long cantidadFacturas) {}

    /** Peticion para guardar un ajuste (uno por vehiculo y mes; si ya existe se reemplaza). */
    @Data
    public static class AjusteDTO {
        @NotBlank(message = "El mes es obligatorio")
        @Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$", message = "El mes debe tener el formato aaaa-mm")
        private String mes;

        @NotNull(message = "Elige el vehiculo")
        private Integer idVehiculo;

        @DecimalMin(value = "0.0001", message = "El rendimiento debe ser mayor a 0")
        private BigDecimal rendimiento;

        @DecimalMin(value = "0.0001", message = "El precio debe ser mayor a 0")
        private BigDecimal precio;

        @NotBlank(message = "Escribe el motivo del ajuste")
        @Size(min = 5, max = 300, message = "El motivo debe tener entre 5 y 300 caracteres")
        private String motivo;
    }
}
