package Api.Cocesna.Exception;

/**
 * Error de negocio cuyo mensaje SÍ se puede mostrar al usuario (lo muestran la web y la app).
 * Para errores inesperados no usar esta clase: el manejador global responde un mensaje genérico
 * y deja el detalle solo en el registro.
 */
public class NegocioException extends RuntimeException {

    public NegocioException(String mensaje) {
        super(mensaje);
    }

    public NegocioException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
