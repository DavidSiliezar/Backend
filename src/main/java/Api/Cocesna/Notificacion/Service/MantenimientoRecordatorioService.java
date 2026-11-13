package Api.Cocesna.Notificacion.Service;

import Api.Cocesna.Registromantenimiento.Entity.RegistromantenimientoEntity;
import Api.Cocesna.Registromantenimiento.Repository.RegistromantenimientoRepository;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Recordatorios de mantenimientos programados (estado "Programado") para todos los técnicos
 * y el responsable del mantenimiento.
 *
 * <p>Los avisos son editables y de periodicidad personalizable: SEMESTRE (180 días antes), CUATRIMESTRE (120, cada 4 meses), TRIMESTRE (90), MES (30), SEMANA (7 días antes), DIA (24 h antes) y HORA (1 h antes).
 * Cada mantenimiento puede traer los suyos; si no, se usan los predeterminados que se editan en la pantalla de
 * Mantenimiento. Se calculan sobre la fecha y la hora de la cita (08:00 si no se indicó hora). Además hay un aviso
 * inmediato al programar y otro si la fecha ya pasó sin atenderse. Cada aviso se envía una sola vez por persona
 * (CLAVE_UNICA) aunque el proceso corra varias veces.</p>
 */
@Slf4j
@Service
public class MantenimientoRecordatorioService {

    private static final String ROL_TECNICO = "Técnico de Mantenimiento";

    static final ZoneId ZONA = ZoneId.of("America/El_Salvador");
    static final int DIAS_VENCIDO_MAXIMO = 14;
    /** El aviso más anticipado es el semestral (180 días antes). */
    static final int DIAS_ANTICIPACION_MAXIMA = 180;
    static final LocalTime HORA_POR_DEFECTO = LocalTime.of(8, 0);
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter CLAVE_CITA = DateTimeFormatter.ofPattern("yyyyMMddHHmm");

    /** Cuánto antes de la cita se envía cada aviso. */
    static Duration anticipacion(String aviso) {
        return switch (aviso) {
            case "SEMESTRE" -> Duration.ofDays(180);
            case "CUATRIMESTRE" -> Duration.ofDays(120);
            case "TRIMESTRE" -> Duration.ofDays(90);
            case "MES" -> Duration.ofDays(30);
            case "SEMANA" -> Duration.ofDays(7);
            case "DIA" -> Duration.ofHours(24);
            case "HORA" -> Duration.ofHours(1);
            default -> throw new IllegalArgumentException("Aviso desconocido: " + aviso);
        };
    }

    /**
     * Margen para enviar un aviso después de su hora exacta (el proceso corre cada 10 minutos). Si el mantenimiento se
     * programó cuando ese momento ya había pasado, no se envía un aviso atrasado: para eso está el aviso al programar.
     */
    static Duration margen(String aviso) {
        return switch (aviso) {
            case "SEMESTRE", "CUATRIMESTRE", "TRIMESTRE", "MES", "SEMANA" -> Duration.ofHours(24);
            case "DIA" -> Duration.ofHours(3);
            default -> Duration.ofMinutes(30);
        };
    }

    private final RegistromantenimientoRepository mantenimientoRepo;
    private final UsuarioRepository usuarioRepo;
    private final NotificacionService notificaciones;
    private final RecordatorioConfigService config;

    public MantenimientoRecordatorioService(RegistromantenimientoRepository mantenimientoRepo,
                                            UsuarioRepository usuarioRepo,
                                            NotificacionService notificaciones,
                                            RecordatorioConfigService config) {
        this.mantenimientoRepo = mantenimientoRepo;
        this.usuarioRepo = usuarioRepo;
        this.notificaciones = notificaciones;
        this.config = config;
    }

    /** Cada 10 minutos (hora de El Salvador). Es idempotente: no repite avisos. */
    @Scheduled(cron = "0 */10 * * * *", zone = "America/El_Salvador")
    public void ejecutarProgramado() {
        try {
            int enviados = procesar(LocalDateTime.now(ZONA));
            if (enviados > 0) log.info("Recordatorios de mantenimiento enviados: {}", enviados);
        } catch (Exception e) {
            log.error("Error al procesar los recordatorios de mantenimiento", e);
        }
    }

    /** Revisa los mantenimientos programados y envía los avisos que correspondan a {@code ahora}. */
    @Transactional
    public int procesar(LocalDateTime ahora) {
        LocalDate hoy = ahora.toLocalDate();
        List<String> predeterminados = config.obtener().getMantenimientoAvisos();
        Date desde = aDate(hoy.minusDays(DIAS_VENCIDO_MAXIMO));
        Date hasta = aDate(hoy.plusDays(DIAS_ANTICIPACION_MAXIMA + 2));
        int enviados = 0;
        for (RegistromantenimientoEntity r : mantenimientoRepo.findProgramadosEntre(desde, hasta)) {
            LocalDate fecha = aLocalDate(r.getFechaentrada());
            if (fecha == null) continue;

            if (fecha.isBefore(hoy)) {
                enviados += avisar(r, fecha, "vencido", ahora);
                continue;
            }
            LocalDateTime cita = fecha.atTime(horaDe(r));
            for (String aviso : RecordatorioConfigService.interpretarAvisos(r.getRecordatorios(), predeterminados)) {
                LocalDateTime momento = cita.minus(anticipacion(aviso));
                boolean llego = !ahora.isBefore(momento);
                boolean aTiempo = ahora.isBefore(cita) && ahora.isBefore(momento.plus(margen(aviso)));
                if (llego && aTiempo) {
                    enviados += avisar(r, fecha, aviso + "-" + cita.format(CLAVE_CITA), ahora);
                }
            }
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
        return avisar(r, fecha, "prog-" + fecha.format(DateTimeFormatter.BASIC_ISO_DATE) + horaClave(r), LocalDateTime.now(ZONA));
    }

    // ------------------------------------------------------------------ internos

    private int avisar(RegistromantenimientoEntity r, LocalDate fecha, String etiqueta, LocalDateTime ahora) {
        boolean inmediato = etiqueta.startsWith("prog-");
        // El aviso al programar es para quienes usarán la unidad; los recordatorios también llegan al responsable
        List<UsuarioEntity> destinatarios = destinatarios(r, !inmediato);
        if (destinatarios.isEmpty()) return 0;

        String tipo;
        String titulo;
        String aviso = etiqueta.contains("-") ? etiqueta.substring(0, etiqueta.indexOf('-')) : etiqueta;
        if (inmediato) {
            tipo = "MANTENIMIENTO_PROGRAMADO";
            titulo = "🔧 Mantenimiento programado";
        } else if ("vencido".equals(etiqueta)) {
            tipo = "MANTENIMIENTO_VENCIDO";
            titulo = "⚠️ Mantenimiento pendiente";
        } else {
            tipo = "MANTENIMIENTO_RECORDATORIO";
            titulo = switch (aviso) {
                case "SEMESTRE" -> "🔧 Mantenimiento en 6 meses";
                case "CUATRIMESTRE" -> "🔧 Mantenimiento en 4 meses";
                case "TRIMESTRE" -> "🔧 Mantenimiento en 3 meses";
                case "MES" -> "🔧 Mantenimiento en 1 mes";
                case "SEMANA" -> "🔧 Mantenimiento en 7 días";
                case "DIA" -> "🔧 Mantenimiento en 24 horas";
                default -> "🔧 Mantenimiento en 1 hora";
            };
        }

        String mensaje = mensaje(r, fecha, aviso);
        int enviados = 0;
        for (UsuarioEntity c : destinatarios) {
            String clave = "MANT-" + r.getIdRegistromantenimiento() + "-" + etiqueta + "-" + c.getIdUsuario();
            String url = esTecnico(c) ? "/pages/conductor/mantenimiento.html" : "/pages/mantenimiento.html";
            if (notificaciones.notificar(c, tipo, titulo, mensaje, url, clave).isPresent()) enviados++;
        }
        return enviados;
    }

    private String mensaje(RegistromantenimientoEntity r, LocalDate fecha, String aviso) {
        String unidad = descripcionVehiculo(r.getVehiculo());
        String tipo = r.getTipoMantenimiento() != null && r.getTipoMantenimiento().getNombretipom() != null
                ? r.getTipoMantenimiento().getNombretipom().toLowerCase() : "";
        String que = tipo.isBlank() ? "mantenimiento" : "mantenimiento " + tipo;
        String lugar = r.getTaller() != null && r.getTaller().getNombretaller() != null ? " en " + r.getTaller().getNombretaller() : "";
        String cuando = fecha.format(FECHA) + (r.getHoraProgramada() != null ? " a las " + r.getHoraProgramada() : "");
        if ("vencido".equals(aviso)) {
            return "El " + que + " de " + unidad + " estaba programado para el " + fecha.format(FECHA)
                    + " y sigue sin atenderse. Coordina con el técnico de mantenimiento.";
        }
        return switch (aviso) {
            case "HORA" -> "En 1 hora toca el " + que + " de " + unidad + lugar + " (" + cuando + "). Entrega la unidad según lo coordinado.";
            case "DIA" -> "En 24 horas toca el " + que + " de " + unidad + lugar + " (" + cuando + ").";
            case "SEMANA" -> "En 7 días: " + que + " de " + unidad + " programado para el " + cuando + lugar + ".";
            case "SEMESTRE", "CUATRIMESTRE", "TRIMESTRE", "MES" -> "Recordatorio con anticipación: " + que + " de " + unidad + " programado para el " + cuando + lugar + ".";
            default -> "Tu unidad " + unidad + " tiene " + que + " programado para el " + cuando + lugar + ".";
        };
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

    /**
     * Todos los técnicos con cuenta activa (cualquiera puede salir con cualquier vehículo, no hay vehículo asignado),
     * más el responsable del mantenimiento si se pide.
     */
    private List<UsuarioEntity> destinatarios(RegistromantenimientoEntity r, boolean incluirResponsable) {
        Map<Integer, UsuarioEntity> unicos = new LinkedHashMap<>();
        for (UsuarioEntity u : usuarioRepo.findByRol_NombrerolIn(List.of(ROL_TECNICO))) {
            if (u == null || u.getIdUsuario() == null || (u.getActivo() != null && u.getActivo() == 0)) continue;
            unicos.putIfAbsent(u.getIdUsuario(), u);
        }
        UsuarioEntity resp = r.getResponsable();
        if (incluirResponsable && resp != null && resp.getIdUsuario() != null && (resp.getActivo() == null || resp.getActivo() != 0)) {
            unicos.putIfAbsent(resp.getIdUsuario(), resp);
        }
        return new ArrayList<>(unicos.values());
    }

    static LocalTime horaDe(RegistromantenimientoEntity r) {
        String h = r.getHoraProgramada();
        if (h == null || h.isBlank()) return HORA_POR_DEFECTO;
        try {
            return LocalTime.parse(h.trim());
        } catch (RuntimeException e) {
            return HORA_POR_DEFECTO;
        }
    }

    private static String horaClave(RegistromantenimientoEntity r) {
        return r.getHoraProgramada() == null ? "" : r.getHoraProgramada().replace(":", "");
    }

    private static boolean esTecnico(UsuarioEntity u) {
        return u.getRol() != null && ROL_TECNICO.equalsIgnoreCase(u.getRol().getNombrerol());
    }

    private static boolean esProgramado(RegistromantenimientoEntity r) {
        return r.getEstadoMantenimiento() != null && r.getEstadoMantenimiento().getNombreestado() != null
                && "programado".equalsIgnoreCase(r.getEstadoMantenimiento().getNombreestado().trim());
    }

    static LocalDate aLocalDate(Date d) {
        return d == null ? null : Instant.ofEpochMilli(d.getTime()).atZone(ZoneId.systemDefault()).toLocalDate();
    }

    static Date aDate(LocalDate d) {
        return Date.from(d.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }
}
