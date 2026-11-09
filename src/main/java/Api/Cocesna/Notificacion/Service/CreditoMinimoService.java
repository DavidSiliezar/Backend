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

/**
 * Avisa cuando el crédito de combustible de una unidad llega al mínimo configurado (monto y/o porcentaje de lo
 * disponible) o se agota. Va al conductor asignado y a administradores y técnicos. Cada nivel se avisa una sola vez
 * por unidad, mes y persona. Se revisa cada 30 minutos y justo después de registrar una carga o cambiar un crédito.
 */
@Slf4j
@Service
public class CreditoMinimoService {

    static final ZoneId ZONA = ZoneId.of("America/El_Salvador");
    public static final String TIPO_MINIMO = "CREDITO_MINIMO";
    public static final String TIPO_AGOTADO = "CREDITO_AGOTADO";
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
            if (enviados > 0) log.info("Avisos de crédito de combustible enviados: {}", enviados);
        } catch (Exception e) {
            log.error("Error al revisar el crédito mínimo de combustible", e);
        }
    }

    /** Igual que {@link #revisar(YearMonth)} para el mes en curso; nunca lanza (se usa tras guardar cargas o créditos). */
    public void revisarMesActualSinFallar() {
        try {
            revisar(YearMonth.now(ZONA));
        } catch (Exception e) {
            log.warn("No se pudo revisar el crédito mínimo de combustible: {}", e.getMessage());
        }
    }

    /** Revisa todas las unidades con crédito de combustible del mes y envía los avisos que falten. */
    @Transactional
    public int revisar(YearMonth periodo) {
        RecordatorioConfigDTO cfg = config.obtener();
        if (!Boolean.TRUE.equals(cfg.getCreditoMinimoActivo())) return 0;

        List<UsuarioEntity> gestion = null;
        int enviados = 0;
        for (CreditoVehiculoDTO f : creditos.resumenPorVehiculo("Combustible", periodo.toString())) {
            String nivel = nivel(f, cfg);
            if (nivel == null) continue;
            if (gestion == null) gestion = usuarioRepo.findByRol_NombrerolIn(NotificacionService.ROLES_GESTION);

            Map<Integer, UsuarioEntity> destinos = new LinkedHashMap<>();
            for (AsignacionvehiculoEntity a : asignacionRepo.findByVehiculoId(f.getIdVehiculo())) {
                if (a.getObservaciones() != null && OBSERVACIONES_NO_VIGENTES.contains(a.getObservaciones())) continue;
                if (a.getUsuario() != null && a.getUsuario().getIdUsuario() != null) destinos.putIfAbsent(a.getUsuario().getIdUsuario(), a.getUsuario());
            }
            gestion.forEach(u -> destinos.putIfAbsent(u.getIdUsuario(), u));

            boolean agotado = "agotado".equals(nivel);
            String titulo = agotado ? "⛽ Crédito de combustible agotado" : "⛽ Crédito de combustible bajo";
            for (UsuarioEntity u : destinos.values()) {
                boolean esConductor = u.getRol() != null && "Conductor".equalsIgnoreCase(u.getRol().getNombrerol());
                String clave = "CRED-" + f.getIdVehiculo() + "-" + periodo + "-" + nivel + "-" + u.getIdUsuario();
                String url = esConductor ? "/pages/conductor/combustible.html" : "/pages/creditos.html";
                if (notificaciones.notificar(u, agotado ? TIPO_AGOTADO : TIPO_MINIMO, titulo, mensaje(f, periodo, agotado, esConductor), url, clave).isPresent()) {
                    enviados++;
                }
            }
        }
        return enviados;
    }

    /** "agotado", "minimo" o null si el crédito está por encima del mínimo (o no hay crédito asignado). */
    public static String nivel(CreditoVehiculoDTO f, RecordatorioConfigDTO cfg) {
        BigDecimal monto = f.getMonto();
        BigDecimal disponible = f.getDisponible();
        if (monto == null || disponible == null || monto.signum() <= 0) return null;
        if (disponible.signum() <= 0) return "agotado";

        BigDecimal umbralMonto = cfg.getCreditoMinimoMonto();
        if (umbralMonto != null && umbralMonto.signum() > 0 && disponible.compareTo(umbralMonto) <= 0) return "minimo";

        Integer umbralPct = cfg.getCreditoMinimoPorcentaje();
        if (umbralPct != null && umbralPct > 0) {
            BigDecimal pct = disponible.multiply(BigDecimal.valueOf(100)).divide(monto, 2, RoundingMode.HALF_UP);
            if (pct.compareTo(BigDecimal.valueOf(umbralPct)) <= 0) return "minimo";
        }
        return null;
    }

    private static String mensaje(CreditoVehiculoDTO f, YearMonth periodo, boolean agotado, boolean esConductor) {
        String unidad = ((f.getMarca() == null ? "" : f.getMarca() + " ") + (f.getModelo() == null ? "" : f.getModelo() + " ")
                + "(" + f.getPlaca() + ")").trim();
        String mes = MESES[periodo.getMonthValue() - 1] + " " + periodo.getYear();
        String montos = String.format(Locale.US, "$%.2f de $%.2f", f.getDisponible(), f.getMonto());
        if (agotado) {
            return "La unidad " + unidad + " ya consumió su crédito de combustible de " + mes + " ($" + String.format(Locale.US, "%.2f", f.getMonto()) + ")."
                    + (esConductor ? " Solicita más crédito al administrador antes de cargar." : " Considera asignar más crédito.");
        }
        return "La unidad " + unidad + " tiene disponible " + montos + " en " + mes + "."
                + (esConductor ? " Planifica tus cargas o solicita más crédito." : " Considera asignar más crédito.");
    }
}
