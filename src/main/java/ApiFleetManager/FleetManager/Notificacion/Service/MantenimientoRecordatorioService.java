package ApiFleetManager.FleetManager.Notificacion.Service;

import ApiFleetManager.FleetManager.Asignacionvehiculo.Entity.AsignacionvehiculoEntity;
import ApiFleetManager.FleetManager.Asignacionvehiculo.Repository.AsignacionvehiculoRepository;
import ApiFleetManager.FleetManager.Registromantenimiento.Entity.RegistromantenimientoEntity;
import ApiFleetManager.FleetManager.Registromantenimiento.Repository.RegistromantenimientoRepository;
import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Vehiculo.Entity.VehiculoEntity;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Recordatorios de mantenimientos programados (estado "Programado") para los conductores asignados a la unidad:
 * al programarlos, 7 dias, 3 dias, 1 dia y el mismo dia antes, y un aviso si la fecha ya paso sin atenderse.
 * Cada aviso se envia una sola vez por conductor (CLAVE_UNICA) aunque el proceso corra varias veces.
 */
@Slf4j
@Service
public class MantenimientoRecordatorioService {

    static final ZoneId ZONA = ZoneId.of("America/El_Salvador");
    static final int[] DIAS_AVISO = {7, 3, 1, 0};
    static final int DIAS_VENCIDO_MAXIMO = 14;
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Set<String> OBSERVACIONES_NO_VIGENTES = Set.of("HISTORIAL_VEHICULO", "TICKET_COMBUSTIBLE");

    private final RegistromantenimientoRepository mantenimientoRepo;
    private final AsignacionvehiculoRepository asignacionRepo;
    private final NotificacionService notificaciones;

    public MantenimientoRecordatorioService(RegistromantenimientoRepository mantenimientoRepo,
                                            AsignacionvehiculoRepository asignacionRepo,
                                            NotificacionService notificaciones) {
        this.mantenimientoRepo = mantenimientoRepo;
        this.asignacionRepo = asignacionRepo;
        this.notificaciones = notificaciones;
    }

    /** Cada hora entre las 07:00 y las 20:00 (hora de El Salvador). Es idempotente: no repite avisos. */
    @Scheduled(cron = "0 0 7-20 * * *", zone = "America/El_Salvador")
    public void ejecutarProgramado() {
        try {
            int enviados = procesar(LocalDate.now(ZONA));
            if (enviados > 0) log.info("Recordatorios de mantenimiento enviados: {}", enviados);
        } catch (Exception e) {
            log.error("Error al procesar los recordatorios de mantenimiento", e);
        }
    }

    /** Revisa los mantenimientos programados y envia los avisos que correspondan para {@code hoy}. */
    @Transactional
    public int procesar(LocalDate hoy) {
        Date desde = aDate(hoy.minusDays(DIAS_VENCIDO_MAXIMO));
        Date hasta = aDate(hoy.plusDays(DIAS_AVISO[0]));
        int enviados = 0;
        for (RegistromantenimientoEntity r : mantenimientoRepo.findProgramadosEntre(desde, hasta)) {
            LocalDate fecha = aLocalDate(r.getFechaentrada());
            if (fecha == null) continue;
            long dias = ChronoUnit.DAYS.between(hoy, fecha);

            String etiqueta;
            if (dias < 0) {
                etiqueta = "vencido";
            } else if (contiene(DIAS_AVISO, (int) dias)) {
                etiqueta = "d" + dias;
            } else {
                continue;
            }
            enviados += avisar(r, fecha, dias, etiqueta);
        }
        return enviados;
    }

    /** Aviso inmediato al programar (o reprogramar) un mantenimiento. */
    @Transactional
    public int notificarProgramacion(Integer idRegistro) {
        RegistromantenimientoEntity r = mantenimientoRepo.findById(idRegistro).orElse(null);
        if (r == null || !esProgramado(r)) return 0;
        LocalDate fecha = aLocalDate(r.getFechaentrada());
        if (fecha == null) return 0;
        long dias = ChronoUnit.DAYS.between(LocalDate.now(ZONA), fecha);
        return avisar(r, fecha, dias, "prog-" + fecha.format(DateTimeFormatter.BASIC_ISO_DATE));
    }

    // ------------------------------------------------------------------ internos

    private int avisar(RegistromantenimientoEntity r, LocalDate fecha, long dias, String etiqueta) {
        List<UsuarioEntity> conductores = conductoresDe(r.getVehiculo());
        if (conductores.isEmpty()) return 0;

        String tipo;
        String titulo;
        if (etiqueta.startsWith("prog-")) {
            tipo = "MANTENIMIENTO_PROGRAMADO";
            titulo = "🔧 Mantenimiento programado";
        } else if ("vencido".equals(etiqueta)) {
            tipo = "MANTENIMIENTO_VENCIDO";
            titulo = "⚠️ Mantenimiento pendiente";
        } else if (dias == 0) {
            tipo = "MANTENIMIENTO_RECORDATORIO";
            titulo = "🔧 Mantenimiento HOY";
        } else if (dias == 1) {
            tipo = "MANTENIMIENTO_RECORDATORIO";
            titulo = "🔧 Mantenimiento mañana";
        } else {
            tipo = "MANTENIMIENTO_RECORDATORIO";
            titulo = "🔧 Mantenimiento en " + dias + " días";
        }

        String mensaje = mensaje(r, fecha, dias, etiqueta);
        int enviados = 0;
        for (UsuarioEntity c : conductores) {
            String clave = "MANT-" + r.getIdRegistromantenimiento() + "-" + etiqueta + "-" + c.getIdUsuario();
            String url = esConductor(c) ? "/pages/conductor/vehiculo.html" : "/pages/mantenimiento.html";
            if (notificaciones.notificar(c, tipo, titulo, mensaje, url, clave).isPresent()) enviados++;
        }
        return enviados;
    }

    private String mensaje(RegistromantenimientoEntity r, LocalDate fecha, long dias, String etiqueta) {
        String unidad = descripcionVehiculo(r.getVehiculo());
        String tipo = r.getTipoMantenimiento() != null && r.getTipoMantenimiento().getNombretipom() != null
                ? r.getTipoMantenimiento().getNombretipom().toLowerCase() : "";
        String que = tipo.isBlank() ? "mantenimiento" : "mantenimiento " + tipo;
        String lugar = r.getTaller() != null && r.getTaller().getNombretaller() != null ? " en " + r.getTaller().getNombretaller() : "";
        if ("vencido".equals(etiqueta)) {
            return "El " + que + " de " + unidad + " estaba programado para el " + fecha.format(FECHA)
                    + " y sigue sin atenderse. Coordina con el técnico de mantenimiento.";
        }
        if (dias == 0) {
            return "Hoy toca el " + que + " de " + unidad + lugar + ". Entrega la unidad según lo coordinado.";
        }
        return "Tu unidad " + unidad + " tiene " + que + " programado para el " + fecha.format(FECHA) + lugar + ".";
    }

    private static String descripcionVehiculo(VehiculoEntity v) {
        if (v == null) return "tu vehículo";
        StringBuilder sb = new StringBuilder();
        try {
            if (v.getTipo() != null && v.getTipo().getModelo() != null) {
                if (v.getTipo().getModelo().getMarca() != null) sb.append(v.getTipo().getModelo().getMarca().getNombremarca()).append(' ');
                sb.append(v.getTipo().getModelo().getNombremodelo()).append(' ');
            }
        } catch (Exception ignored) {
            // datos de marca/modelo opcionales para el texto
        }
        sb.append('(').append(v.getPlaca()).append(')');
        return sb.toString().trim();
    }

    /** Conductores con el vehiculo asignado (sin historicos ni tickets) y cuenta activa, sin repetir. */
    private List<UsuarioEntity> conductoresDe(VehiculoEntity v) {
        if (v == null) return List.of();
        Map<Integer, UsuarioEntity> unicos = new LinkedHashMap<>();
        for (AsignacionvehiculoEntity a : asignacionRepo.findByVehiculoId(v.getIdVehiculo())) {
            if (a.getObservaciones() != null && OBSERVACIONES_NO_VIGENTES.contains(a.getObservaciones())) continue;
            UsuarioEntity u = a.getUsuario();
            if (u == null || (u.getActivo() != null && u.getActivo() == 0)) continue;
            unicos.putIfAbsent(u.getIdUsuario(), u);
        }
        return new ArrayList<>(unicos.values());
    }

    private static boolean esConductor(UsuarioEntity u) {
        return u.getRol() != null && "Conductor".equalsIgnoreCase(u.getRol().getNombrerol());
    }

    private static boolean esProgramado(RegistromantenimientoEntity r) {
        return r.getEstadoMantenimiento() != null && r.getEstadoMantenimiento().getNombreestado() != null
                && "programado".equalsIgnoreCase(r.getEstadoMantenimiento().getNombreestado().trim());
    }

    private static boolean contiene(int[] valores, int x) {
        for (int v : valores) if (v == x) return true;
        return false;
    }

    static LocalDate aLocalDate(Date d) {
        return d == null ? null : Instant.ofEpochMilli(d.getTime()).atZone(ZoneId.systemDefault()).toLocalDate();
    }

    static Date aDate(LocalDate d) {
        return Date.from(d.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }
}
