package Api.Cocesna.Exception;

import Api.Cocesna.Response.ApiResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler manejador = new GlobalExceptionHandler();

    @Test
    @DisplayName("Lo inesperado responde un mensaje genérico, sin el texto interno")
    void inesperadoGenerico() {
        ResponseEntity<ApiResponse<Object>> r = manejador.handleRuntimeException(new RuntimeException("ORA-00942: table or view does not exist"));
        assertEquals(500, r.getStatusCode().value());
        assertEquals(GlobalExceptionHandler.MENSAJE_GENERICO, r.getBody().getMessage());

        ResponseEntity<ApiResponse<Object>> r2 = manejador.handleAllExceptions(new Exception("java.io.IOException: detalle interno"));
        assertFalse(r2.getBody().getMessage().contains("detalle interno"));
    }

    @Test
    @DisplayName("Los mensajes de negocio se conservan")
    void negocioSeConserva() {
        assertEquals("El sistema ya cuenta con usuarios registrados.",
                manejador.handleNegocioException(new NegocioException("El sistema ya cuenta con usuarios registrados.")).getBody().getMessage());
        // IllegalStateException creada en el código de la aplicación (como en vales)
        assertEquals("No se pudo guardar la firma. Intenta de nuevo.",
                manejador.handleRuntimeException(new IllegalStateException("No se pudo guardar la firma. Intenta de nuevo.")).getBody().getMessage());
        assertEquals("Datos incorrectos: El kilometraje no es válido",
                manejador.handleIllegalArgumentException(new IllegalArgumentException("El kilometraje no es válido")).getBody().getMessage());
    }

    @Test
    @DisplayName("Un IllegalArgumentException de una librería no muestra su texto técnico")
    void argumentoDeLibreria() {
        NumberFormatException deLibreria = assertThrows(NumberFormatException.class, () -> Integer.parseInt("abc"));
        String msg = manejador.handleIllegalArgumentException(deLibreria).getBody().getMessage();
        assertFalse(msg.contains("abc"));
        assertTrue(msg.startsWith("Datos incorrectos"));
    }

    @Test
    @DisplayName("Una IllegalStateException de una librería tampoco se muestra")
    void estadoDeLibreria() {
        IllegalStateException deLibreria = assertThrows(IllegalStateException.class, () -> new java.util.ArrayList<Integer>().iterator().remove());
        assertEquals(GlobalExceptionHandler.MENSAJE_GENERICO, manejador.handleRuntimeException(deLibreria).getBody().getMessage());
    }
}
