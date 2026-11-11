package Api.Cocesna.SolicitudCredito.Service;

import Api.Cocesna.Asignacionvehiculo.Entity.AsignacionvehiculoEntity;
import Api.Cocesna.Asignacionvehiculo.Repository.AsignacionvehiculoRepository;
import Api.Cocesna.Credito.Service.CreditoService;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Notificacion.DTO.SolicitudCreditoDTO;
import Api.Cocesna.Notificacion.Service.NotificacionService;
import Api.Cocesna.PrecioCombustible.Service.PrecioCombustibleService;
import Api.Cocesna.SolicitudCredito.DTO.ResolverSolicitudDTO;
import Api.Cocesna.SolicitudCredito.DTO.SolicitudCreditoVistaDTO;
import Api.Cocesna.SolicitudCredito.Entity.SolicitudCreditoEntity;
import Api.Cocesna.SolicitudCredito.Repository.SolicitudCreditoRepository;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Solicitudes de creditos de combustible: el conductor las crea desde la app, la gestion (Administrador / Tecnico)
 * las revisa en la web. Aprobar suma el monto al credito de combustible del mes actual del vehiculo.
 */
@Service
@Transactional(readOnly = true)
public class SolicitudCreditoService {

    public static final String URL_GESTION = "/pages/solicitudesCredito.html";
    public static final String URL_CONDUCTOR = "/pages/conductor/solicitudes-credito.html";
    public static final String TIPO_SOLICITUD_RESUELTA = "SOLICITUD_CREDITO_RESUELTA";

    private static final Set<String> OBSERVACIONES_NO_VIGENTES = Set.of("HISTORIAL_VEHICULO", "TICKET_COMBUSTIBLE");

    private final SolicitudCreditoRepository repo;
    private final UsuarioRepository usuarioRepo;
    private final AsignacionvehiculoRepository asignacionRepo;
    private final NotificacionService notificaciones;
    private final CreditoService creditoService;
    private final PrecioCombustibleService precios;

    public SolicitudCreditoService(SolicitudCreditoRepository repo, UsuarioRepository usuarioRepo,
                                   AsignacionvehiculoRepository asignacionRepo, NotificacionService notificaciones,
                                   CreditoService creditoService, PrecioCombustibleService precios) {
        this.repo = repo;
        this.usuarioRepo = usuarioRepo;
        this.asignacionRepo = asignacionRepo;
        this.notificaciones = notificaciones;
        this.creditoService = creditoService;
        this.precios = precios;
    }

    // ------------------------------------------------------------------ conductor

    /** Guarda la solicitud y avisa a la gestion. @return cuantos usuarios recibieron el aviso. */
    @Transactional
    public int crear(SolicitudCreditoDTO dto, String correo) {
        if (dto.getGalones() == null || dto.getGalones() <= 0) {
            throw new IllegalArgumentException("Indica la cantidad de galones que necesitas");
        }
        UsuarioEntity conductor = usuario(correo);
        VehiculoEntity vehiculo = vehiculoAsignado(conductor);
        if (vehiculo == null) {
            throw new IllegalArgumentException("No tienes un vehículo asignado; no es posible solicitar créditos de combustible");
        }
        BigDecimal galones = BigDecimal.valueOf(dto.getGalones()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal precio = precios.precioParaVehiculo(vehiculo.getTipocombustible());

        SolicitudCreditoEntity s = new SolicitudCreditoEntity();
        s.setConductor(conductor);
        s.setVehiculo(vehiculo);
        s.setGalones(galones);
        s.setMonto(galones.multiply(precio).setScale(2, RoundingMode.HALF_UP));
        Api.Cocesna.Credito.DTO.CreditoVehiculoDTO credito = creditoService.creditoDelVehiculo(
                CreditoService.COMBUSTIBLE, vehiculo.getIdVehiculo(), java.time.YearMonth.now());
        BigDecimal disponible = credito.getDisponible();
        if (disponible.signum() > 0 && s.getMonto().compareTo(disponible) <= 0) {
            throw new IllegalArgumentException(String.format(java.util.Locale.US,
                    "Ya tienes crédito de combustible suficiente: te quedan $%,.2f y esta solicitud es de $%,.2f. Usa tu crédito disponible o solicita una cantidad mayor a lo que te queda.",
                    disponible, s.getMonto()));
        }
        String motivo = dto.getMotivo() == null ? null : dto.getMotivo().trim();
        s.setMotivo(motivo == null || motivo.isEmpty() ? null : motivo);
        s.setEstado(SolicitudCreditoEntity.PENDIENTE);
        s.setFechaSolicitud(new Date());
        repo.save(s);

        String mensaje = NotificacionService.nombreCompleto(conductor) + " solicita créditos de combustible: " + pedido(s)
                + (s.getVehiculo() != null ? " (" + s.getVehiculo().getPlaca() + ")" : "") + ".";
        if (s.getMotivo() != null) mensaje += " Motivo: " + s.getMotivo();
        return notificaciones.notificarGestion(NotificacionService.TIPO_SOLICITUD_CREDITO,
                "Solicitud de créditos de combustible", mensaje, URL_GESTION);
    }

    @Transactional
    public void eliminar(Integer id) {
        SolicitudCreditoEntity s = repo.findById(id)
                .orElseThrow(() -> new Api.Cocesna.Exception.ResourceNotFoundException("Solicitud no encontrada con ID: " + id));
        repo.delete(s);
    }

    public List<SolicitudCreditoVistaDTO> misSolicitudes(String correo) {
        UsuarioEntity u = usuario(correo);
        return repo.delConductor(u.getIdUsuario()).stream().map(SolicitudCreditoService::aVista).collect(Collectors.toList());
    }

    // ------------------------------------------------------------------ gestion

    public List<SolicitudCreditoVistaDTO> listar(String estadoRaw) {
        String estado = normalizarEstado(estadoRaw);
        return repo.listar(estado).stream().map(s -> {
            SolicitudCreditoVistaDTO d = aVista(s);
            if (SolicitudCreditoEntity.PENDIENTE.equals(s.getEstado()) && s.getVehiculo() != null && s.getMonto() != null) {
                BigDecimal disp = disponibleDe(s);
                d.setDisponibleActual(disp);
                d.setMontoSugerido(s.getMonto().subtract(disp).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP));
            }
            return d;
        }).collect(Collectors.toList());
    }

    private BigDecimal disponibleDe(SolicitudCreditoEntity s) {
        BigDecimal disp = creditoService.creditoDelVehiculo(CreditoService.COMBUSTIBLE, s.getVehiculo().getIdVehiculo(),
                java.time.YearMonth.now()).getDisponible();
        return disp == null || disp.signum() < 0 ? BigDecimal.ZERO : disp;
    }

    private BigDecimal faltante(SolicitudCreditoEntity s) {
        if (s.getMonto() == null) return BigDecimal.ZERO;
        return s.getMonto().subtract(disponibleDe(s)).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    public long pendientes() {
        return repo.countByEstado(SolicitudCreditoEntity.PENDIENTE);
    }

    @Transactional
    public SolicitudCreditoVistaDTO aprobar(Integer id, ResolverSolicitudDTO dto, String correo) {
        SolicitudCreditoEntity s = pendiente(id);
        if (s.getVehiculo() == null) {
            throw new IllegalArgumentException("El conductor no tenía vehículo asignado al pedir el crédito; asígnelo desde Créditos.");
        }
        BigDecimal monto = dto == null ? null : dto.getMontoAprobado();
        if (monto == null) {
            monto = faltante(s);
            if (monto.signum() <= 0) {
                throw new IllegalArgumentException("El vehículo ya tiene crédito disponible suficiente para esta solicitud; rechácela o indique un monto.");
            }
        }
        if (monto.signum() <= 0) {
            throw new IllegalArgumentException("Indique el monto en dólares que se suma al crédito de combustible");
        }
        monto = monto.setScale(2, RoundingMode.HALF_UP);
        creditoService.sumarAlMesActual(CreditoService.COMBUSTIBLE, s.getVehiculo().getIdVehiculo(), monto, correo);

        cerrar(s, SolicitudCreditoEntity.APROBADA, monto, dto == null ? null : dto.getRespuesta(), correo);
        String mensaje = String.format(Locale.US, "Se agregaron $%.2f de crédito de combustible para %s este mes.",
                monto, s.getVehiculo().getPlaca());
        if (s.getRespuesta() != null) mensaje += " " + s.getRespuesta();
        notificaciones.notificar(s.getConductor(), TIPO_SOLICITUD_RESUELTA, "Solicitud de crédito aprobada", mensaje, URL_CONDUCTOR, null);
        return aVista(s);
    }

    @Transactional
    public SolicitudCreditoVistaDTO rechazar(Integer id, ResolverSolicitudDTO dto, String correo) {
        SolicitudCreditoEntity s = pendiente(id);
        cerrar(s, SolicitudCreditoEntity.RECHAZADA, null, dto == null ? null : dto.getRespuesta(), correo);
        String mensaje = "Tu solicitud de créditos de combustible (" + pedido(s) + ") fue rechazada."
                + (s.getRespuesta() != null ? " Motivo: " + s.getRespuesta() : "");
        notificaciones.notificar(s.getConductor(), TIPO_SOLICITUD_RESUELTA, "Solicitud de crédito rechazada", mensaje, URL_CONDUCTOR, null);
        return aVista(s);
    }

    // ------------------------------------------------------------------ internos

    private void cerrar(SolicitudCreditoEntity s, String estado, BigDecimal montoAprobado, String respuesta, String correo) {
        String r = respuesta == null ? null : respuesta.trim();
        s.setEstado(estado);
        s.setMontoAprobado(montoAprobado);
        s.setRespuesta(r == null || r.isEmpty() ? null : r);
        s.setResolvio(usuarioRepo.findByCorreoIgnoreCase(correo).orElse(null));
        s.setFechaResolucion(new Date());
        repo.save(s);
    }

    private SolicitudCreditoEntity pendiente(Integer id) {
        SolicitudCreditoEntity s = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada con ID: " + id));
        if (!SolicitudCreditoEntity.PENDIENTE.equals(s.getEstado())) {
            throw new IllegalArgumentException("La solicitud ya fue " + s.getEstado().toLowerCase(Locale.ROOT));
        }
        return s;
    }

    private VehiculoEntity vehiculoAsignado(UsuarioEntity u) {
        return asignacionRepo.findByUsuarioId(u.getIdUsuario()).stream()
                .filter(a -> a.getObservaciones() == null || !OBSERVACIONES_NO_VIGENTES.contains(a.getObservaciones()))
                .map(AsignacionvehiculoEntity::getVehiculo)
                .filter(v -> v != null)
                .findFirst()
                .orElse(null);
    }

    private UsuarioEntity usuario(String correo) {
        return usuarioRepo.findByCorreoIgnoreCase(correo)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
    }

    static String normalizarEstado(String estado) {
        if (estado == null || estado.isBlank() || "todas".equalsIgnoreCase(estado.trim())) return null;
        String e = estado.trim();
        if (SolicitudCreditoEntity.PENDIENTE.equalsIgnoreCase(e)) return SolicitudCreditoEntity.PENDIENTE;
        if (SolicitudCreditoEntity.APROBADA.equalsIgnoreCase(e)) return SolicitudCreditoEntity.APROBADA;
        if (SolicitudCreditoEntity.RECHAZADA.equalsIgnoreCase(e)) return SolicitudCreditoEntity.RECHAZADA;
        throw new IllegalArgumentException("Estado inválido. Use Pendiente, Aprobada o Rechazada");
    }

    private static String pedido(SolicitudCreditoEntity s) {
        StringBuilder p = new StringBuilder();
        if (s.getGalones() != null) p.append(String.format(Locale.US, "%.2f gal", s.getGalones()));
        if (s.getMonto() != null) {
            if (p.length() > 0) p.append(" / ");
            p.append(String.format(Locale.US, "$%.2f", s.getMonto()));
        }
        return p.toString();
    }

    static SolicitudCreditoVistaDTO aVista(SolicitudCreditoEntity s) {
        SolicitudCreditoVistaDTO d = new SolicitudCreditoVistaDTO();
        d.setIdSolicitud(s.getIdSolicitud());
        UsuarioEntity c = s.getConductor();
        if (c != null) {
            d.setIdConductor(c.getIdUsuario());
            d.setConductor(NotificacionService.nombreCompleto(c));
            d.setCorreoConductor(c.getCorreo());
        }
        VehiculoEntity v = s.getVehiculo();
        if (v != null) {
            d.setIdVehiculo(v.getIdVehiculo());
            d.setPlaca(v.getPlaca());
            d.setTipoCombustibleVehiculo(v.getTipocombustible());
        }
        d.setMonto(s.getMonto());
        d.setGalones(s.getGalones());
        d.setMotivo(s.getMotivo());
        d.setEstado(s.getEstado());
        d.setMontoAprobado(s.getMontoAprobado());
        d.setRespuesta(s.getRespuesta());
        if (s.getResolvio() != null) d.setResueltoPor(NotificacionService.nombreCompleto(s.getResolvio()));
        d.setFechaSolicitud(s.getFechaSolicitud());
        d.setFechaResolucion(s.getFechaResolucion());
        return d;
    }
}
