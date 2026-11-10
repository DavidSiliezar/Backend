package Api.Cocesna.Vehiculo;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Date;

public final class EstadoPoliza {

    public static final String SIN_POLIZA = "SIN_POLIZA";
    public static final String SIN_VENCIMIENTO = "SIN_VENCIMIENTO";
    public static final String VIGENTE = "VIGENTE";
    public static final String POR_VENCER = "POR_VENCER";
    public static final String VENCIDA = "VENCIDA";
    public static final int DIAS_AVISO = 30;

    private static final ZoneId ZONA = ZoneId.of("America/El_Salvador");

    private EstadoPoliza() {}

    public static Long diasParaVencer(Date vencimiento, LocalDate hoy) {
        if (vencimiento == null) return null;
        LocalDate fin = vencimiento instanceof java.sql.Date sql
                ? sql.toLocalDate()
                : vencimiento.toInstant().atZone(ZONA).toLocalDate();
        return ChronoUnit.DAYS.between(hoy, fin);
    }

    public static String calcular(String poliza, Date vencimiento, LocalDate hoy) {
        if (poliza == null || poliza.isBlank()) return SIN_POLIZA;
        Long dias = diasParaVencer(vencimiento, hoy);
        if (dias == null) return SIN_VENCIMIENTO;
        if (dias < 0) return VENCIDA;
        if (dias <= DIAS_AVISO) return POR_VENCER;
        return VIGENTE;
    }

    public static LocalDate hoy() {
        return LocalDate.now(ZONA);
    }
}
