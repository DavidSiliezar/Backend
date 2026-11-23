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

    /** Cambio minimo de PRECIO por galon de un vehiculo con el que el total llega al objetivo (el rendimiento no se toca). */
    public record Sugerencia(Integer idVehiculo, String placa, Double precioActual, Double precioSugerido,
                             Double cambioPorcentaje, Double valorNuevo, Double totalNuevo, Double diferenciaResidual,
                             boolean cambioGrande) {}

    public record AjusteVista(Integer idAjuste, String mes, Integer idVehiculo, String placa, Double rendimiento, Double precio,
                              String motivo, String registradoPor, Date fecha) {}

    /**
     * @param objetivo        total que debe cuadrar (vales pedidos del mes, o el valor escrito a mano); null si no hay
     * @param objetivoOrigen  "vales" (solicitudes de vales aprobadas en el mes), "manual" o null
     * @param totalVehiculos  suma de las hojas de sitio, ya con los ajustes
     * @param totalPlantas    facturas de plantas que se liquidan en el mes
     * @param diferencia      objetivo - total (null si no hay objetivo)
     * @param cuadra          true si la diferencia es menor a medio centavo
     * @param valesUsados     valor de los vales (cupones) ligados a facturas que se liquidan en el mes
     * @param cantidadValesUsados cuantos vales son
     * @param diferenciaVales valesUsados - total liquidado (informativo; el objetivo del cuadre no cambia)
     */
    public record Cuadre(String mes, Double objetivo, String objetivoOrigen, Double totalVehiculos, Double totalPlantas,
                         Double total, Double diferencia, boolean cuadra, List<FilaVehiculo> vehiculos,
                         List<Sugerencia> sugerencias, List<AjusteVista> ajustes,
                         Double valesUsados, long cantidadValesUsados, Double diferenciaVales) {}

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
