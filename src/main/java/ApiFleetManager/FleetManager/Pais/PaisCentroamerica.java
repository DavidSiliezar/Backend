package ApiFleetManager.FleetManager.Pais;

import java.util.Arrays;
import java.util.regex.Pattern;

public enum PaisCentroamerica {

    SV("El Salvador", "DUI", "^[0-9]{8}-[0-9]$", "00000000-0", "^[267][0-9]{3}-[0-9]{4}$", "0000-0000", "2, 6 o 7"),
    GT("Guatemala", "DPI", "^[0-9]{4} [0-9]{5} [0-9]{4}$", "0000 00000 0000", "^[2-7][0-9]{3}-[0-9]{4}$", "0000-0000", "2, 3, 4, 5, 6 o 7"),
    BZ("Belice", "Seguro Social", "^[0-9]{7,9}$", "0000000", "^[2-7][0-9]{2}-[0-9]{4}$", "000-0000", "2, 3, 4, 5, 6 o 7"),
    HN("Honduras", "DNI", "^[0-9]{4}-[0-9]{4}-[0-9]{5}$", "0000-0000-00000", "^[2389][0-9]{3}-[0-9]{4}$", "0000-0000", "2, 3, 8 o 9"),
    NI("Nicaragua", "Cédula", "^[0-9]{3}-[0-9]{6}-[0-9]{4}[A-Z]$", "000-000000-0000A", "^[2578][0-9]{3}-[0-9]{4}$", "0000-0000", "2, 5, 7 u 8"),
    CR("Costa Rica", "Cédula", "^[0-9]-[0-9]{4}-[0-9]{4}$", "0-0000-0000", "^[2-8][0-9]{3}-[0-9]{4}$", "0000-0000", "2, 3, 4, 5, 6, 7 u 8");

    public static final PaisCentroamerica POR_DEFECTO = SV;

    private final String nombre;
    private final String etiquetaDocumento;
    private final Pattern patronDocumento;
    private final String formatoDocumento;
    private final Pattern patronTelefono;
    private final String formatoTelefono;
    private final String iniciosTelefono;

    PaisCentroamerica(String nombre, String etiquetaDocumento, String patronDocumento, String formatoDocumento,
                      String patronTelefono, String formatoTelefono, String iniciosTelefono) {
        this.nombre = nombre;
        this.etiquetaDocumento = etiquetaDocumento;
        this.patronDocumento = Pattern.compile(patronDocumento);
        this.formatoDocumento = formatoDocumento;
        this.patronTelefono = Pattern.compile(patronTelefono);
        this.formatoTelefono = formatoTelefono;
        this.iniciosTelefono = iniciosTelefono;
    }

    public String getNombre() {
        return nombre;
    }

    public static PaisCentroamerica desdeCodigo(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return POR_DEFECTO;
        }
        String limpio = codigo.trim().toUpperCase();
        return Arrays.stream(values())
                .filter(p -> p.name().equals(limpio))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("El país indicado no es válido. Países permitidos: El Salvador, Guatemala, Belice, Honduras, Nicaragua y Costa Rica"));
    }

    public void validarDocumento(String documento) {
        if (documento == null || !patronDocumento.matcher(documento.trim()).matches()) {
            throw new IllegalArgumentException("El documento de identidad (" + etiquetaDocumento + ") de " + nombre + " debe tener el formato " + formatoDocumento);
        }
    }

    public void validarTelefono(String telefono) {
        if (telefono == null || !patronTelefono.matcher(telefono.trim()).matches()) {
            throw new IllegalArgumentException("El teléfono de " + nombre + " debe tener el formato " + formatoTelefono + " y comenzar con " + iniciosTelefono);
        }
    }
}
