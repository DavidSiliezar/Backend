package Api.Cocesna.Vale.Service;

import Api.Cocesna.Config.CloudinaryService;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Notificacion.Service.NotificacionService;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.InterfacesWeb;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vale.DTO.ResolverValeDTO;
import Api.Cocesna.Vale.DTO.SolicitudValeDTO;
import Api.Cocesna.Vale.DTO.SolicitudValeVistaDTO;
import Api.Cocesna.Vale.DTO.ValeLineaDTO;
import Api.Cocesna.Vale.Entity.SolicitudValeDetalleEntity;
import Api.Cocesna.Vale.Entity.SolicitudValeEntity;
import Api.Cocesna.Vale.Repository.SolicitudValeRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Base64;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Vales de combustible. Alguien revisa los carros y manda la lista de placas con la cantidad de vales (de 5, 10 y 20)
 * de cada una; un Administrador la acepta, firma el vale y puede elegir que lo reciba otra persona.
 * El combustible se maneja en dinero (US$): ya no hay galones ni precio por galon.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
public class ValeService {

    public static final String URL_GESTION = "/pages/solicitudesVale.html";
    public static final String URL_USUARIO = "/pages/conductor/solicitudes-vale.html";
    public static final String TIPO_SOLICITUD_VALE = "SOLICITUD_VALE";
    public static final String TIPO_VALE_RESUELTO = "VALE_RESUELTO";

    static final int MAX_FIRMA_BYTES = 600 * 1024;
    private static final String CARPETA_FIRMAS = "cocesna/firmas";

    private final SolicitudValeRepository repo;
    private final UsuarioRepository usuarioRepo;
    private final VehiculoRepository vehiculoRepo;
    private final NotificacionService notificaciones;
    private final CloudinaryService cloudinary;

    public ValeService(SolicitudValeRepository repo, UsuarioRepository usuarioRepo, VehiculoRepository vehiculoRepo,
                       NotificacionService notificaciones, CloudinaryService cloudinary) {
        this.repo = repo;
        this.usuarioRepo = usuarioRepo;
        this.vehiculoRepo = vehiculoRepo;
        this.notificaciones = notificaciones;
        this.cloudinary = cloudinary;
    }

    // ------------------------------------------------------------------ quien solicita

    /** Guarda la solicitud y avisa a la gestion. */
    @Transactional
    public SolicitudValeVistaDTO crear(SolicitudValeDTO dto, String correo) {
        if (dto == null || dto.getLineas() == null || dto.getLineas().isEmpty()) {
            throw new IllegalArgumentException("Agrega al menos una placa con sus vales");
        }
        UsuarioEntity solicitante = usuario(correo);
        if (dto.getIdSolicitante() != null && !dto.getIdSolicitante().equals(solicitante.getIdUsuario())) {
            // la gestion registra la solicitud a nombre de quien realmente pidio los vales
            if (!InterfacesWeb.puedeEditarSolicitudes(solicitante.getRol() != null ? solicitante.getRol().getNombrerol() : null,
                    solicitante.getInterfaces())) {
                throw new IllegalArgumentException("Solo la gestión puede registrar la solicitud a nombre de otra persona");
            }
            solicitante = usuarioRepo.findById(dto.getIdSolicitante())
                    .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + dto.getIdSolicitante()));
            if (solicitante.getActivo() != null && solicitante.getActivo() == 0) {
                throw new IllegalArgumentException("Ese usuario está inactivo; elige a otra persona");
            }
        }

        SolicitudValeEntity s = new SolicitudValeEntity();
        s.setSolicitante(solicitante);
        s.setMotivo(limpiar(dto.getMotivo()));
        s.setEstado(SolicitudValeEntity.PENDIENTE);
        s.setFechaSolicitud(new Date());

        Set<Integer> vistos = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        for (ValeLineaDTO linea : dto.getLineas()) {
            VehiculoEntity v = vehiculoRepo.findById(linea.getIdVehiculo())
                    .orElseThrow(() -> new ResourceNotFoundException("Vehículo no encontrado con ID: " + linea.getIdVehiculo()));
            if (!vistos.add(v.getIdVehiculo())) {
                throw new IllegalArgumentException("La placa " + v.getPlaca() + " está repetida; agrupa sus vales en una sola línea");
            }
            int v5 = cantidad(linea.getVales5());
            int v10 = cantidad(linea.getVales10());
            int v20 = cantidad(linea.getVales20());
            BigDecimal totalLinea = SolicitudValeDetalleEntity.totalDe(v5, v10, v20);
            if (totalLinea.signum() <= 0) {
                throw new IllegalArgumentException("La placa " + v.getPlaca() + " no tiene vales; indica al menos uno de 5, 10 o 20");
            }
            if (linea.getTotal() != null && linea.getTotal().compareTo(totalLinea) != 0) {
                throw new IllegalArgumentException(String.format(Locale.US,
                        "El total de la placa %s no coincide: con esos vales suma $%.2f y llegó $%.2f",
                        v.getPlaca(), totalLinea, linea.getTotal()));
            }
            SolicitudValeDetalleEntity d = new SolicitudValeDetalleEntity();
            d.setSolicitud(s);
            d.setVehiculo(v);
            d.setVales5(v5);
            d.setVales10(v10);
            d.setVales20(v20);
            d.setTotal(totalLinea);
            s.getDetalles().add(d);
            total = total.add(totalLinea);
        }
        if (dto.getTotal() != null && dto.getTotal().compareTo(total) != 0) {
            throw new IllegalArgumentException(String.format(Locale.US,
                    "El total general no coincide: las placas suman $%.2f y llegó $%.2f", total, dto.getTotal()));
        }
        s.setTotal(total);
        repo.save(s);

        String mensaje = String.format(Locale.US, "%s solicita vales de combustible para %d placa(s) por un total de $%.2f.",
                NotificacionService.nombreCompleto(solicitante), s.getDetalles().size(), total);
        if (s.getMotivo() != null) mensaje += " Motivo: " + s.getMotivo();
        notificaciones.notificarGestion(TIPO_SOLICITUD_VALE, "Solicitud de vales de combustible", mensaje, URL_GESTION);
        return aVista(s);
    }

    /** Solicitudes que el usuario hizo o que le toca recibir. */
    public List<SolicitudValeVistaDTO> mias(String correo) {
        UsuarioEntity u = usuario(correo);
        return repo.delUsuario(u.getIdUsuario()).stream().map(ValeService::aVista).collect(Collectors.toList());
    }

    // ------------------------------------------------------------------ gestion

    public List<SolicitudValeVistaDTO> listar(String estadoRaw) {
        return repo.listar(normalizarEstado(estadoRaw)).stream().map(ValeService::aVista).collect(Collectors.toList());
    }

    public long pendientes() {
        return repo.countByEstado(SolicitudValeEntity.PENDIENTE);
    }

    /** Acepta la solicitud: exige la firma de quien aprueba y permite elegir otra persona que reciba los vales. */
    @Transactional
    public SolicitudValeVistaDTO aprobar(Integer id, ResolverValeDTO dto, String correo) {
        SolicitudValeEntity s = pendiente(id);
        if (dto == null || dto.getFirmaBase64() == null || dto.getFirmaBase64().isBlank()) {
            throw new IllegalArgumentException("Firma el vale para aprobar la solicitud");
        }
        UsuarioEntity entrega = null;
        if (dto.getIdUsuarioEntrega() != null) {
            entrega = usuarioRepo.findById(dto.getIdUsuarioEntrega())
                    .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + dto.getIdUsuarioEntrega()));
            if (entrega.getActivo() != null && entrega.getActivo() == 0) {
                throw new IllegalArgumentException("La persona elegida para recibir los vales está inactiva");
            }
        }
        s.setFirmaUrl(subirFirma(dto.getFirmaBase64()));
        s.setEntregarA(entrega);
        cerrar(s, SolicitudValeEntity.APROBADA, dto.getRespuesta(), correo);

        UsuarioEntity quienRecibe = entrega != null ? entrega : s.getSolicitante();
        String mensaje = String.format(Locale.US, "Tus vales de combustible por $%.2f fueron aprobados y firmados.", s.getTotal());
        if (s.getRespuesta() != null) mensaje += " " + s.getRespuesta();
        notificaciones.notificar(s.getSolicitante(), TIPO_VALE_RESUELTO, "Solicitud de vales aprobada", mensaje, URL_USUARIO, null);
        if (entrega != null && !entrega.getIdUsuario().equals(s.getSolicitante().getIdUsuario())) {
            notificaciones.notificar(quienRecibe, TIPO_VALE_RESUELTO, "Vales de combustible para recoger",
                    String.format(Locale.US, "%s solicitó vales por $%.2f y te los entregarán a ti.",
                            NotificacionService.nombreCompleto(s.getSolicitante()), s.getTotal()), URL_USUARIO, null);
        }
        return aVista(s);
    }

    @Transactional
    public SolicitudValeVistaDTO rechazar(Integer id, ResolverValeDTO dto, String correo) {
        SolicitudValeEntity s = pendiente(id);
        cerrar(s, SolicitudValeEntity.RECHAZADA, dto == null ? null : dto.getRespuesta(), correo);
        String mensaje = String.format(Locale.US, "Tu solicitud de vales de combustible por $%.2f fue rechazada.", s.getTotal())
                + (s.getRespuesta() != null ? " Motivo: " + s.getRespuesta() : "");
        notificaciones.notificar(s.getSolicitante(), TIPO_VALE_RESUELTO, "Solicitud de vales rechazada", mensaje, URL_USUARIO, null);
        return aVista(s);
    }

    @Transactional
    public void eliminar(Integer id) {
        SolicitudValeEntity s = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada con ID: " + id));
        repo.delete(s);
    }

    // ------------------------------------------------------------------ internos

    private void cerrar(SolicitudValeEntity s, String estado, String respuesta, String correo) {
        s.setEstado(estado);
        s.setRespuesta(limpiar(respuesta));
        s.setResolvio(usuarioRepo.findByCorreoIgnoreCase(correo).orElse(null));
        s.setFechaResolucion(new Date());
        repo.save(s);
    }

    private SolicitudValeEntity pendiente(Integer id) {
        SolicitudValeEntity s = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada con ID: " + id));
        if (!SolicitudValeEntity.PENDIENTE.equals(s.getEstado())) {
            throw new IllegalArgumentException("La solicitud ya fue " + s.getEstado().toLowerCase(Locale.ROOT));
        }
        return s;
    }

    private UsuarioEntity usuario(String correo) {
        return usuarioRepo.findByCorreoIgnoreCase(correo)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
    }

    private static int cantidad(Integer n) {
        if (n == null) return 0;
        if (n < 0 || n > 99) {
            throw new IllegalArgumentException("La cantidad de vales debe estar entre 0 y 99");
        }
        return n;
    }

    private static String limpiar(String texto) {
        String t = texto == null ? null : texto.trim();
        return t == null || t.isEmpty() ? null : t;
    }

    private String subirFirma(String base64) {
        String limpio = base64.contains(",") ? base64.substring(base64.indexOf(',') + 1) : base64;
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(limpio.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("La firma no tiene un formato válido.");
        }
        if (bytes.length == 0 || bytes.length > MAX_FIRMA_BYTES) {
            throw new IllegalArgumentException("La firma está vacía o es demasiado grande.");
        }
        try {
            return cloudinary.uploadBytes(bytes, CARPETA_FIRMAS);
        } catch (IOException e) {
            log.error("No se pudo subir la firma del vale", e);
            throw new IllegalStateException("No se pudo guardar la firma. Intenta de nuevo.");
        }
    }

    static String normalizarEstado(String estado) {
        if (estado == null || estado.isBlank() || "todas".equalsIgnoreCase(estado.trim())) return null;
        String e = estado.trim();
        if (SolicitudValeEntity.PENDIENTE.equalsIgnoreCase(e)) return SolicitudValeEntity.PENDIENTE;
        if (SolicitudValeEntity.APROBADA.equalsIgnoreCase(e)) return SolicitudValeEntity.APROBADA;
        if (SolicitudValeEntity.RECHAZADA.equalsIgnoreCase(e)) return SolicitudValeEntity.RECHAZADA;
        throw new IllegalArgumentException("Estado inválido. Use Pendiente, Aprobada o Rechazada");
    }

    static SolicitudValeVistaDTO aVista(SolicitudValeEntity s) {
        SolicitudValeVistaDTO d = new SolicitudValeVistaDTO();
        d.setIdSolicitudVale(s.getIdSolicitudVale());
        if (s.getSolicitante() != null) {
            d.setIdSolicitante(s.getSolicitante().getIdUsuario());
            d.setSolicitante(NotificacionService.nombreCompleto(s.getSolicitante()));
        }
        d.setMotivo(s.getMotivo());
        d.setEstado(s.getEstado());
        d.setTotal(s.getTotal());
        d.setLineas(s.getDetalles().stream().map(x -> {
            ValeLineaDTO l = new ValeLineaDTO();
            if (x.getVehiculo() != null) {
                l.setIdVehiculo(x.getVehiculo().getIdVehiculo());
                l.setPlaca(x.getVehiculo().getPlaca());
            }
            l.setVales5(x.getVales5());
            l.setVales10(x.getVales10());
            l.setVales20(x.getVales20());
            l.setTotal(x.getTotal());
            return l;
        }).collect(Collectors.toList()));
        d.setRespuesta(s.getRespuesta());
        if (s.getResolvio() != null) d.setResueltoPor(NotificacionService.nombreCompleto(s.getResolvio()));
        if (s.getEntregarA() != null) {
            d.setIdUsuarioEntrega(s.getEntregarA().getIdUsuario());
            d.setEntregarA(NotificacionService.nombreCompleto(s.getEntregarA()));
        }
        d.setFirmaUrl(s.getFirmaUrl());
        d.setFechaSolicitud(s.getFechaSolicitud());
        d.setFechaResolucion(s.getFechaResolucion());
        return d;
    }
}
