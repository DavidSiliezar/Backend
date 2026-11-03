package ApiFleetManager.FleetManager.Security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;

class Argon2PasswordEncoderTest {

    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        passwordEncoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }

    @Test
    @DisplayName("Debe generar hash Argon2id válido y verificar la contraseña correctamente")
    void testArgon2EncodingAndMatching() {
        String rawPassword = "SuperSecretPassword123!";
        String encoded = passwordEncoder.encode(rawPassword);

        assertNotNull(encoded);
        assertTrue(encoded.startsWith("$argon2id$"), "El hash debe tener el prefijo de algoritmo $argon2id$");
        assertNotEquals(rawPassword, encoded);

        // Verificar match
        assertTrue(passwordEncoder.matches(rawPassword, encoded), "La contraseña correcta debe coincidir con el hash");
        assertFalse(passwordEncoder.matches("WrongPassword", encoded), "Una contraseña errónea no debe coincidir");
    }
}
