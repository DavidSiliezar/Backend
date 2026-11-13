package Api.Cocesna.Vehiculo;

import Api.Cocesna.Vehiculo.DTO.VehiculoDTO;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class VehiculoValidationTest {

    private Validator validator;

    @BeforeEach
    void setUp() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @Test
    @DisplayName("Debe pasar la validación con un VehiculoDTO válido")
    void testVehiculoValido() {
        VehiculoDTO dto = new VehiculoDTO();
        dto.setPlaca("MI-1234");
        dto.setAnio(2023);
        dto.setKilometraje(15000.0);
        dto.setNumerovin("1HGCR2F83HA123456");
        dto.setTipoCombustible("Gasolina");
        dto.setEstado("Operativo");
        dto.setFkTipo(1);

        Set<ConstraintViolation<VehiculoDTO>> violations = validator.validate(dto);
        assertTrue(violations.isEmpty(), "No debería haber violaciones de validación");
    }

    @Test
    @DisplayName("Debe fallar si el estado no es uno de los permitidos")
    void testVehiculoEstadoInvalido() {
        VehiculoDTO dto = new VehiculoDTO();
        dto.setPlaca("MI-1234");
        dto.setKilometraje(15000.0);
        dto.setNumerovin("1HGCR2F83HA123456");
        dto.setTipoCombustible("Gasolina");
        dto.setEstado("EstadoInventado");
        dto.setFkTipo(1);

        Set<ConstraintViolation<VehiculoDTO>> violations = validator.validate(dto);
        assertFalse(violations.isEmpty(), "Debe fallar por estado inválido");
        assertTrue(violations.stream().anyMatch(v -> v.getMessage().contains("Operativo, Mantenimiento, Revisión o En uso")));
    }

    @Test
    @DisplayName("Debe pasar la validación con estado En uso")
    void testVehiculoEstadoEnUso() {
        VehiculoDTO dto = new VehiculoDTO();
        dto.setPlaca("MI-1234");
        dto.setAnio(2023);
        dto.setKilometraje(15000.0);
        dto.setNumerovin("1HGCR2F83HA123456");
        dto.setTipoCombustible("Diésel");
        dto.setEstado("En uso");
        dto.setFkTipo(1);

        Set<ConstraintViolation<VehiculoDTO>> violations = validator.validate(dto);
        assertTrue(violations.isEmpty(), "Debería ser válido con estado En uso");
    }

    @Test
    @DisplayName("En una actualización el tipo de combustible puede omitirse, pero no puede ser inválido")
    void testVehiculoTipoCombustibleInvalido() {
        VehiculoDTO dto = new VehiculoDTO();
        dto.setPlaca("MI-1234");
        dto.setAnio(2023);
        dto.setKilometraje(15000.0);
        dto.setNumerovin("1HGCR2F83HA123456");
        dto.setEstado("Operativo");
        dto.setFkTipo(1);

        Set<ConstraintViolation<VehiculoDTO>> violationsNulo = validator.validate(dto);
        assertTrue(violationsNulo.isEmpty(), "Al actualizar solo el kilometraje no se exige el tipo de combustible");

        dto.setTipoCombustible("Invalido");
        Set<ConstraintViolation<VehiculoDTO>> violationsInvalido = validator.validate(dto);
        assertFalse(violationsInvalido.isEmpty(), "Debe fallar cuando tipoCombustible no es Diésel ni Gasolina");
    }

    @Test
    @DisplayName("Debe fallar si la matrícula no cumple el formato MI-1234")
    void testVehiculoPlacaInvalida() {
        VehiculoDTO dto = new VehiculoDTO();
        dto.setPlaca("!@#$%^&*()");
        dto.setAnio(2023);
        dto.setKilometraje(15000.0);
        dto.setNumerovin("1HGCR2F83HA123456");
        dto.setTipoCombustible("Gasolina");
        dto.setEstado("Operativo");
        dto.setFkTipo(1);

        Set<ConstraintViolation<VehiculoDTO>> violations = validator.validate(dto);
        assertFalse(violations.isEmpty(), "Debe fallar por placa inválida");
        assertTrue(violations.stream().anyMatch(v -> v.getMessage().contains("MI-1234")));
    }

    private VehiculoDTO dtoConPlaca(String placa) {
        VehiculoDTO dto = new VehiculoDTO();
        dto.setPlaca(placa);
        dto.setAnio(2023);
        dto.setKilometraje(15000.0);
        dto.setNumerovin("1HGCR2F83HA123456");
        dto.setTipoCombustible("Gasolina");
        dto.setEstado("Operativo");
        dto.setFkTipo(1);
        return dto;
    }

    @Test
    @DisplayName("La matrícula acepta MI-#### y rechaza el formato viejo con P")
    void matriculaMI() {
        assertTrue(validator.validate(dtoConPlaca("MI-1079")).isEmpty());
        assertTrue(validator.validate(dtoConPlaca("mi-2150")).isEmpty(), "En minúscula también; el servicio la guarda en mayúscula");
        assertFalse(validator.validate(dtoConPlaca("P123-456")).isEmpty());
        assertFalse(validator.validate(dtoConPlaca("MI1079")).isEmpty());
        assertFalse(validator.validate(dtoConPlaca("MI-12")).isEmpty());
    }
}
