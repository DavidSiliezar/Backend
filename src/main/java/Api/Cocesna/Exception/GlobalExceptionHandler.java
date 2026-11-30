package Api.Cocesna.Exception;

import Api.Cocesna.Response.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;

import java.util.stream.Collectors;

@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Object>> handleDataIntegrityViolationException(DataIntegrityViolationException ex) {
        log.error("Conflicto de integridad de datos (Foreign Key o Constraints): ", ex);
        String mensaje = "El registro que intentas asignar no existe o hay un conflicto de datos (ej: dato duplicado). Revisa las dependencias y el orden de inserción.";

        if (ex.getCause() != null && ex.getCause().getCause() != null) {
            String causeMessage = ex.getCause().getCause().getMessage();
            if (causeMessage.contains("ORA-02291")) {
                mensaje = "La llave foránea (Foreign Key) enviada no existe en la tabla principal. Primero debes insertar el dato del cual depende este registro.";
            } else if (causeMessage.contains("ORA-00001")) {
                mensaje = "Violación de restricción única (UNIQUE constraint). El dato ya existe en la base de datos.";
            } else if (causeMessage.contains("ORA-02290")) {
                mensaje = "Los datos no cumplen con el formato o condición requerida (Restricción CHECK violada). Por favor, revisa el formato.";
            } else if (causeMessage.contains("ORA-01400")) {
                mensaje = "Se intentó insertar un valor nulo en una columna que no lo permite (NOT NULL constraint).";
            } else if (causeMessage.contains("ORA-32795")) {
                mensaje = "No se puede insertar un valor en una columna generada automáticamente (GENERATED ALWAYS). No envíes el ID en el cuerpo del POST.";
            } else if (causeMessage.contains("ORA-12899")) {
                mensaje = "El texto enviado es demasiado largo. Supera el límite máximo de caracteres permitido por el sistema.";
            } else if (causeMessage.contains("ORA-02292")) {
                mensaje = "No se puede eliminar este registro porque tiene otros datos asociados a él. Elimina primero las dependencias.";
            } else if (causeMessage.contains("ORA-20001") || causeMessage.contains("ORA-20002") || causeMessage.contains("ORA-20003")) {
                int idx = causeMessage.indexOf("ORA-200");
                if (idx != -1) {
                    mensaje = causeMessage.substring(idx).split("\n")[0];
                } else {
                    mensaje = causeMessage;
                }
            }
        }

        ApiResponse<Object> response = new ApiResponse<>(false, mensaje, null);
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Object>> handleResourceNotFoundException(ResourceNotFoundException ex) {
        log.warn("Recurso no encontrado: {}", ex.getMessage());
        ApiResponse<Object> response = new ApiResponse<>(false, ex.getMessage(), null);
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Object>> handleIllegalArgumentException(IllegalArgumentException ex) {
        // Los mensajes de negocio de la aplicación se muestran; los de librerías (texto técnico) no.
        if (!esDeLaAplicacion(ex)) {
            log.error("Argumento inválido (librería): ", ex);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiResponse<>(false, "Datos incorrectos. Revisa la información enviada.", null));
        }
        log.warn("Argumento inválido: {}", ex.getMessage());
        ApiResponse<Object> response = new ApiResponse<>(false, "Datos incorrectos: " + ex.getMessage(), null);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(NegocioException.class)
    public ResponseEntity<ApiResponse<Object>> handleNegocioException(NegocioException ex) {
        log.error("Error de negocio: ", ex);
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiResponse<>(false, ex.getMessage(), null));
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<ApiResponse<Object>> handleParametroIncorrecto(Exception ex) {
        log.warn("Parámetro incorrecto: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiResponse<>(false, "Falta un parámetro o tiene un formato incorrecto.", null));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Object>> handleValidationExceptions(MethodArgumentNotValidException ex) {
        log.error("Error de validación de Spring: ", ex);

        String mensajes = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> "[" + fe.getField() + "] " + fe.getDefaultMessage())
                .collect(Collectors.joining(", "));
        ApiResponse<Object> response = new ApiResponse<>(false, "Validación fallida: " + mensajes, null);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Object>> handleMethodNotSupportedException(HttpRequestMethodNotSupportedException ex) {
        log.warn("Método HTTP no soportado: {}", ex.getMessage());
        ApiResponse<Object> response = new ApiResponse<>(false, "Método HTTP no soportado para esta ruta.", null);
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(response);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Object>> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException ex) {
        log.error("El archivo excede el tamaño máximo permitido: ", ex);
        ApiResponse<Object> response = new ApiResponse<>(false, "El archivo (imagen) excede el límite de tamaño permitido.", null);
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(response);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<Object>> handleMediaTypeNotSupportedException(HttpMediaTypeNotSupportedException ex) {
        log.warn("Tipo de contenido no soportado: {}", ex.getMessage());
        ApiResponse<Object> response = new ApiResponse<>(false, "Formato de contenido no soportado. Se esperaba JSON o FormData.", null);
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(response);
    }

    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<ApiResponse<Object>> handleNoHandlerFoundException(NoHandlerFoundException ex) {
        log.warn("Ruta no encontrada: {}", ex.getRequestURL());
        ApiResponse<Object> response = new ApiResponse<>(false, "La ruta o endpoint solicitado no existe en el servidor.", null);
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Object>> handleHttpMessageNotReadableException(HttpMessageNotReadableException ex) {
        log.error("Error al leer el JSON: ", ex);
        ApiResponse<Object> response = new ApiResponse<>(false, "Error en el formato de los datos enviados (JSON malformado o campos incorrectos).", null);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Object>> handleAccessDeniedException(AccessDeniedException ex) {
        log.warn("Acceso denegado: {}", ex.getMessage());
        ApiResponse<Object> response = new ApiResponse<>(false, "Acceso denegado: No tienes los permisos necesarios para realizar esta acción.", null);
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Object>> handleAuthenticationException(AuthenticationException ex) {
        log.warn("Error de autenticación: {}", ex.getMessage());
        ApiResponse<Object> response = new ApiResponse<>(false, "Error de autenticación: Tu sesión ha expirado o no has iniciado sesión.", null);
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
    }

    /** Mensaje para lo inesperado: el detalle (clase, texto, traza) queda solo en el registro. */
    static final String MENSAJE_GENERICO = "Ocurrió un error inesperado. Intenta de nuevo y, si continúa, avisa al administrador.";

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ApiResponse<Object>> handleRuntimeException(RuntimeException ex) {
        // IllegalStateException lanzada por el propio código (p. ej. vales) lleva un mensaje pensado para el usuario.
        if (ex instanceof IllegalStateException && esDeLaAplicacion(ex)) {
            log.error("Error de negocio: ", ex);
            return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiResponse<>(false, ex.getMessage(), null));
        }
        log.error("Error inesperado: ", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new ApiResponse<>(false, MENSAJE_GENERICO, null));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Object>> handleAllExceptions(Exception ex) {
        log.error("Excepción no controlada: ", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new ApiResponse<>(false, MENSAJE_GENERICO, null));
    }

    /** true si la excepción se creó en el código de la aplicación (paquete Api.Cocesna) y no en una librería. */
    static boolean esDeLaAplicacion(Throwable ex) {
        StackTraceElement[] traza = ex.getStackTrace();
        return traza != null && traza.length > 0 && traza[0].getClassName().startsWith("Api.Cocesna.");
    }
}
