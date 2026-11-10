package Api.Cocesna.Notificacion.Service;

import Api.Cocesna.Asignacionvehiculo.Entity.AsignacionvehiculoEntity;
import Api.Cocesna.Asignacionvehiculo.Repository.AsignacionvehiculoRepository;
import Api.Cocesna.Credito.DTO.CreditoVehiculoDTO;
import Api.Cocesna.Credito.Service.CreditoService;
import Api.Cocesna.Notificacion.DTO.RecordatorioConfigDTO;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
public class CreditoMinimoService {

    static final ZoneId ZONA = ZoneId.of("America/El_Salvador");
    public static final String TIPO_AVISO = "CREDITO_AVISO";
    public static final String TIPO_ADVERTENCIA = "CREDITO_ADVERTENCIA";
    public static final String TIPO_CRITICO = "CREDITO_CRITICO";
    public static final String TIPO_AGOTADO = "CREDITO_AGOTADO";

    public static final String NIVEL_AVISO = "aviso";
    public static final String NIVEL_ADVERTENCIA = "advertencia";
    public static final String NIVEL_CRITICO = "critico";
    public static final String NIVEL_AGOTADO = "agotado";

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final BigDecimal UMBRAL_AVISO = BigDecimal.valueOf(50);
    private static final BigDecimal UMBRAL_ADVERTENCIA = BigDecimal.valueOf(80);
    private static final BigDecimal UMBRAL_CRITICO = BigDecimal.valueOf(95);

    private static final List<String> TIPOS_CREDITO = List.of(CreditoService.COMBUSTIBLE, CreditoService.MANTENIMIENTO);
    private static final Set<String> OBSERVACIONES_NO_VIGENTES = Set.of("HISTORIAL_VEHICULO", "TICKET_COMBUSTIBLE");
    private static final String[] MESES = {"enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto",
            "septiembre", "octubre", "noviembre", "diciembre"};

    private final CreditoService creditos;
    private final RecordatorioConfigService config;
    private final NotificacionService notificaciones;
    private final AsignacionvehiculoRepository asignacionRepo;
    private final UsuarioRepository usuarioRepo;

    public CreditoMinimoService(CreditoService creditos, RecordatorioConfigService config, NotificacionService notificaciones,
                                AsignacionvehiculoRepository asignacionRepo, UsuarioRepository usuarioRepo) {
        this.creditos = creditos;
        this.config = config;
        this.notificaciones = notificaciones;
        this.asignacionRepo = asignacionRepo;
        this.usuarioRepo = usuarioRepo;
    }

    @Scheduled(cron = "0 */30 * * * *", zone = "America/El_Salvador")
    public void ejecutarProgramado() {
        try {
            int enviados = revisar(YearMonth.now(ZONA));
            if (enviados > 0) log.info("Avisos de consumo de créditos enviados: {}", enviados);
        } catch (Exception e) {
            log.error("Error al revisar el consumo de créditos", e);
        }
    }

    public void revisarMesActualSinFallar() {
        try {
            revisar(YearMonth.now(ZONA));
        } catch (Exception e) {
            log.warn("No se pudo revisar el consumo de créditos: {}", e.getMessage());
        }
    }

    @Transactional
    public int revisar(YearMonth periodo) {
        RecordatorioConfigDTO cfg = config.obtener();
        if (!Boolean.TRUE.equals(cfg.getCreditoMinimoActivo())) return 0;

        List<UsuarioEntity> gestion = null;
        int enviados = 0;
        for (String tipo : TIPOS_CREDITO) {
            for (CreditoVehiculoDTO f : creditos.resumenPorVehiculo(tipo, periodo.toString())) {
                String nivel = nivel(f);
                if (nivel == null) continue;
                if (gestion == null) gestion = usuarioRepo.findByRol_NombrerolIn(NotificacionService.ROLES_GESTION);

                Map<Integer, UsuarioEntity> destinos = new LinkedHashMap<>();
                for (AsignacionvehiculoEntity a : asignacionRepo.findByVehiculoId(f.getIdVehiculo())) {
                    if (a.getObservaciones() != null && OBSERVACIONES_NO_VIGENTES.contains(a.getObservaciones())) continue;
                    if (a.getUsuario() != null && a.getUsuario().getIdUsuario() != null) destinos.putIfAbsent(a.getUsuario().getIdUsuario(), a.getUsuario());
                }
                gestion.forEach(u -> destinos.putIfAbsent(u.getIdUsuario(), u));

                boolean combustible = CreditoService.COMBUSTIBLE.equals(tipo);
                for (UsuarioEntity u : destinos.values()) {
                    boolean esConductor = u.getRol() != null && "Conductor".equalsIgnoreCase(u.getRol().getNombrerol());
                    String clave = "CRED-" + (combustible ? "C" : "M") + "-" + f.getIdVehiculo() + "-" + periodo + "-" + nivel + "-" + u.getIdUsuario();
                    String url = esConductor
                            ? (combustible ? "/pages/conductor/combustible.html" : "/pages/conductor/mantenimiento.html")
                            : (combustible ? "/pages/creditos.html" : "/pages/creditos.html?tipo=Mantenimiento");
                    if (notificaciones.notificar(u, tipoNotificacion(nivel), titulo(nivel, combustible), mensaje(f, periodo, nivel, combustible, esConductor), url, clave).isPresent()) {
                        enviados++;
                    }
                }
            }
        }
        return enviados;
    }

    public static BigDecimal porcentajeConsumido(CreditoVehiculoDTO f) {
        BigDecimal monto = f.getMonto();
        if (monto == null || monto.signum() <= 0) return null;
        BigDecimal gastado = f.getGastado();
        if (gastado == null) {
            BigDecimal disponible = f.getDisponible() == null ? monto : f.getDisponible();
            gastado = monto.subtract(disponible);
        }
        return gastado.multiply(CIEN).divide(monto, 6, RoundingMode.DOWN);
    }

    public static String nivel(CreditoVehiculoDTO f) {
        BigDecimal pct = porcentajeConsumido(f);
        if (pct == null) return null;
        if (pct.compareTo(CIEN) >= 0) return NIVEL_AGOTADO;
        if (pct.compareTo(UMBRAL_CRITICO) >= 0) return NIVEL_CRITICO;
        if (pct.compareTo(UMBRAL_ADVERTENCIA) >= 0) return NIVEL_ADVERTENCIA;
        if (pct.compareTo(UMBRAL_AVISO) >= 0) return NIVEL_AVISO;
        return null;
    }

    static String tipoNotificacion(String nivel) {
        switch (nivel) {
            case NIVEL_AGOTADO: return TIPO_AGOTADO;
            case NIVEL_CRITICO: return TIPO_CRITICO;
            case NIVEL_ADVERTENCIA: return TIPO_ADVERTENCIA;
            default: return TIPO_AVISO;
        }
    }

    static String titulo(String nivel, boolean combustible) {
        String credito = combustible ? "combustible" : "mantenimiento";
        switch (nivel) {
            case NIVEL_AGOTADO: return "🚫 Crédito de " + credito + " agotado";
            case NIVEL_CRITICO: return "🚨 CRÍTICO: crédito de " + credito + " al 95 %";
            case NIVEL_ADVERTENCIA: return "⚠️ Advertencia: crédito de " + credito + " al 80 %";
            default: return "ℹ️ Crédito de " + credito + " al 50 %";
        }
    }

    private static String mensaje(CreditoVehiculoDTO f, YearMonth periodo, String nivel, boolean combustible, boolean esConductor) {
        String unidad = ((f.getMarca() == null ? "" : f.getMarca() + " ") + (f.getModelo() == null ? "" : f.getModelo() + " ")
                + "(" + f.getPlaca() + ")").trim();
        String mes = MESES[periodo.getMonthValue() - 1] + " " + periodo.getYear();
        String credito = combustible ? "combustible" : "mantenimiento";
        BigDecimal pct = porcentajeConsumido(f);
        String disponible = String.format(Locale.US, "$%.2f de $%.2f", f.getDisponible() == null ? BigDecimal.ZERO : f.getDisponible(), f.getMonto());
        String accionConductor = combustible ? " Solicita más crédito al administrador antes de cargar." : " Avisa al administrador antes de llevar la unidad al taller.";

        if (NIVEL_AGOTADO.equals(nivel)) {
            return "La unidad " + unidad + " ya consumió su crédito de " + credito + " de " + mes + " ($"
                    + String.format(Locale.US, "%.2f", f.getMonto()) + ")."
                    + (esConductor ? accionConductor : " Considera asignar más crédito.");
        }
        String uso = "La unidad " + unidad + " ya usó el " + (pct == null ? "" : pct.setScale(0, RoundingMode.DOWN).toPlainString() + " %")
                + " de su crédito de " + credito + " de " + mes + "; quedan " + disponible + ".";
        if (NIVEL_CRITICO.equals(nivel)) {
            return "Nivel CRÍTICO. " + uso + (esConductor ? accionConductor : " Asigna más crédito para evitar que se agote.");
        }
        if (NIVEL_ADVERTENCIA.equals(nivel)) {
            return uso + (esConductor ? " Planifica tus gastos o solicita más crédito." : " Considera asignar más crédito.");
        }
        return uso + (esConductor ? " Lleva control de tus gastos del mes." : " Solo informativo.");
    }
}
