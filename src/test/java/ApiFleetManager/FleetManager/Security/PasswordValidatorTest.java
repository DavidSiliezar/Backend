package ApiFleetManager.FleetManager.Security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class PasswordValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "ClaveSegura2026!",
            "SuperSecretPassword123#",
            "FleetManager2026@",
            "Admin123$",
            "P@ssw0rd",
            "ContraseñaSegura1!",
            "Aa1!aaaa",
            "Zz9?xxxx"
    })
    @DisplayName("Debe aceptar contraseñas válidas que cumplen mayúscula, minúscula, número y carácter especial")
    void testPasswordsValidas(String password) {
        assertTrue(PasswordValidator.isValid(password), "Debería ser válida: " + password);
        assertDoesNotThrow(() -> PasswordValidator.validate(password));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Aa1!",               // Menor a 8 caracteres
            "clavesegura2026!",   // Sin mayúsculas
            "CLAVESEGURA2026!",   // Sin minúsculas
            "ClaveSeguraTotal!",  // Sin números
            "ClaveSegura2026",    // Sin carácter especial
            "Contraseña2026",     // Letra ñ no debe contar como carácter especial
            "Clave Segura 2026!", // Con espacios intermedios
            "   ",                // Solo espacios
            ""                    // Cadena vacía
    })
    @DisplayName("Debe rechazar contraseñas que no cumplen con los requisitos de seguridad")
    void testPasswordsInvalidas(String password) {
        assertFalse(PasswordValidator.isValid(password), "Debería ser inválida: " + password);
        assertThrows(IllegalArgumentException.class, () -> PasswordValidator.validate(password));
    }

    @Test
    @DisplayName("Debe rechazar contraseña nula")
    void testPasswordNula() {
        assertFalse(PasswordValidator.isValid(null));
        assertThrows(IllegalArgumentException.class, () -> PasswordValidator.validate(null));
    }
}
