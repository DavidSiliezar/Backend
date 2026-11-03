package ApiFleetManager.FleetManager.Security;

import java.util.regex.Pattern;

/**
 * Validador de políticas de seguridad para contraseñas.
 * Requiere:
 * - Al menos 8 caracteres de longitud.
 * - Al menos una letra mayúscula (A-Z).
 * - Al menos una letra minúscula (a-z).
 * - Al menos un dígito numérico (0-9).
 * - Al menos un carácter especial / símbolo (ej: !@#$%^&*()_+-=[]{}|;':",./<>?~`¡¿).
 * - Sin espacios en blanco.
 */
public final class PasswordValidator {

    private PasswordValidator() {
        // Clase de utilería con métodos estáticos, prevenir instanciación
    }

    public static final String PASSWORD_REGEX = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^a-zA-Z0-9\\sáéíóúÁÉÍÓÚñÑüÜ])\\S{8,}$";
    public static final String PASSWORD_MESSAGE = "La contraseña debe tener al menos 8 caracteres, e incluir al menos una letra mayúscula, una minúscula, un número y un carácter especial.";

    private static final Pattern PATTERN = Pattern.compile(PASSWORD_REGEX);

    /**
     * Evalúa si una contraseña cumple con todas las reglas de complejidad y longitud.
     *
     * @param password Contraseña en texto plano a validar.
     * @return true si cumple con todos los requisitos de seguridad; false en caso contrario.
     */
    public static boolean isValid(String password) {
        if (password == null) {
            return false;
        }
        return PATTERN.matcher(password).matches();
    }

    /**
     * Valida la contraseña y lanza IllegalArgumentException con mensaje explicativo si no es válida.
     *
     * @param password Contraseña en texto plano a validar.
     * @throws IllegalArgumentException si es nula, vacía o no cumple la política de seguridad.
     */
    public static void validate(String password) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("La contraseña es obligatoria.");
        }
        if (!isValid(password)) {
            throw new IllegalArgumentException(PASSWORD_MESSAGE);
        }
    }
}
