package Api.Cocesna.Vehiculo.DTO;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class VehiculoDTO {

    private Integer idVehiculo;

    @NotBlank(message = "La placa es obligatoria")
    @Pattern(regexp = "^[Mm][Ii]-[0-9]{3,6}$", message = "La matrícula debe tener el formato MI-1234")
    private String placa;

    @NotNull(message = "El año es obligatorio")
    @Min(value = 1900, message = "El año debe ser mayor o igual a 1900")
    @Max(value = 2100, message = "El año debe ser menor o igual a 2100")
    private Integer anio;

    @NotNull(message = "El kilometraje es obligatorio")
    @DecimalMin(value = "0.0", message = "El kilometraje debe ser mayor o igual a 0")
    private Double kilometraje;

    @jakarta.validation.constraints.DecimalMin(value = "0.01", message = "El rendimiento debe ser mayor a 0")
    @jakarta.validation.constraints.DecimalMax(value = "999.99", message = "El rendimiento no puede superar 999.99 km por galon")
    private Double rendimientoManual;

    @NotBlank(message = "El número VIN es obligatorio")
    @Pattern(regexp = "^[A-Za-z0-9]{11,17}$", message = "El número VIN debe contener entre 11 y 17 caracteres alfanuméricos")
    private String numerovin;

    @Pattern(regexp = "^(Diésel|Diesel|Gasolina)$", message = "El tipo de combustible del vehículo debe ser Diésel o Gasolina")
    private String tipoCombustible;

    @Size(max = 100, message = "La aseguradora no puede superar 100 caracteres")
    private String aseguradora;

    @Size(max = 100, message = "La póliza no puede superar 100 caracteres")
    @Pattern(regexp = "^[A-Za-z0-9#./ -]*$", message = "La póliza solo admite letras, números, guiones, puntos, # y /")
    private String poliza;

    @com.fasterxml.jackson.annotation.JsonFormat(pattern = "yyyy-MM-dd")
    private java.util.Date vencimientoPoliza;

    private String estadoPoliza;
    private Long diasVencimientoPoliza;

    @NotBlank(message = "El estado es obligatorio")
    @Pattern(regexp = "^(Operativo|Mantenimiento|Revisión|En uso)$", message = "El estado debe ser: Operativo, Mantenimiento, Revisión o En uso")
    private String estado;

    @NotNull(message = "El tipo de vehículo es obligatorio")
    private Integer fkTipo;

    private String nombreTipo;
    private String nombreModelo;
    private String nombreMarca;
    
    private String imagen;
    private String imagenPublicId;

    public java.util.List<String> getImagenes() {
        if (imagen == null || imagen.isBlank()) {
            return java.util.Collections.emptyList();
        }
        return java.util.Arrays.stream(imagen.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(java.util.stream.Collectors.toList());
    }
}
