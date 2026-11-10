package Api.Cocesna.Falla;

import Api.Cocesna.Falla.Service.FallaService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FallaKilometrajeTest {

    @Test
    @DisplayName("Acepta kilometrajes coherentes con el registrado del vehículo")
    void aceptaValoresCoherentes() {
        assertDoesNotThrow(() -> FallaService.validarKilometraje(null, 45000.0));
        assertDoesNotThrow(() -> FallaService.validarKilometraje(45000.0, 45000.0));
        assertDoesNotThrow(() -> FallaService.validarKilometraje(50000.0, 45000.0));
        assertDoesNotThrow(() -> FallaService.validarKilometraje(1200.0, null));
    }

    @Test
    @DisplayName("Rechaza kilometrajes menores, desproporcionados o fuera de rango")
    void rechazaValoresIncoherentes() {
        assertThrows(IllegalArgumentException.class, () -> FallaService.validarKilometraje(44999.0, 45000.0));
        assertThrows(IllegalArgumentException.class, () -> FallaService.validarKilometraje(50000.1, 45000.0));
        assertThrows(IllegalArgumentException.class, () -> FallaService.validarKilometraje(-1.0, null));
        assertThrows(IllegalArgumentException.class, () -> FallaService.validarKilometraje(99_999_999.0, null));
    }
}
