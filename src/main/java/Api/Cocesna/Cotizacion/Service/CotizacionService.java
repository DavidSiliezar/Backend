package Api.Cocesna.Cotizacion.Service;

import Api.Cocesna.Cotizacion.DTO.CotizacionDTO;
import Api.Cocesna.Cotizacion.DTO.ElegirCotizacionDTO;
import Api.Cocesna.Cotizacion.Entity.CotizacionEntity;
import Api.Cocesna.Cotizacion.Repository.CotizacionRepository;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Registromantenimiento.Entity.RegistromantenimientoEntity;
import Api.Cocesna.Registromantenimiento.Repository.RegistromantenimientoRepository;
import Api.Cocesna.Taller.Entity.TallerEntity;
import Api.Cocesna.Taller.Repository.TallerRepository;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Cotizaciones por mantenimiento: se pide precio a varios talleres y se elige uno. Reglas:
 * minimo dos cotizaciones para elegir; si la elegida no es la mas barata hay que dejar el motivo;
 * al elegir, el taller del mantenimiento pasa a ser el ganador. Con una eleccion hecha ya no se agregan
 * ni se quitan cotizaciones (primero se deshace la eleccion).
 */
@Service
@Transactional(readOnly = true)
public class CotizacionService {

    static final int MIN_COTIZACIONES = 2;
    static final int MIN_MOTIVO = 10;
    private static final int ESTADO_COMPLETADO = 3;
    private static final int ESTADO_DENEGADO = 4;

    private final CotizacionRepository repo;
    private final RegistromantenimientoRepository registroRepo;
    private final TallerRepository tallerRepo;
    private final UsuarioRepository usuarioRepo;

    public CotizacionService(CotizacionRepository repo, RegistromantenimientoRepository registroRepo,
                             TallerRepository tallerRepo, UsuarioRepository usuarioRepo) {
        this.repo = repo;
        this.registroRepo = registroRepo;
        this.tallerRepo = tallerRepo;
        this.usuarioRepo = usuarioRepo;
    }

    public List<CotizacionDTO> listar(Integer idRegistro) {
        return aDTOs(repo.delRegistro(idRegistro), idRegistro);
    }

    @Transactional
    public List<CotizacionDTO> agregar(Integer idRegistro, CotizacionDTO dto, String correo) {
        RegistromantenimientoEntity registro = registro(idRegistro);
        validarAbierto(registro);
        List<CotizacionEntity> actuales = repo.delRegistro(idRegistro);
        if (actuales.stream().anyMatch(c -> c.getElegida() != null && c.getElegida() == 1)) {
            throw new IllegalArgumentException("Ya se eligió una cotización. Deshaz la elección para agregar otra.");
        }
        TallerEntity taller = tallerRepo.findById(dto.getIdTaller())
                .orElseThrow(() -> new ResourceNotFoundException("Taller no encontrado con ID: " + dto.getIdTaller()));
        if (repo.existsByRegistro_IdRegistromantenimientoAndTaller_IdTaller(idRegistro, taller.getIdTaller())) {
            throw new IllegalArgumentException("El taller " + taller.getNombretaller() + " ya cotizó este mantenimiento.");
        }
        BigDecimal monto = dto.getMonto() == null ? BigDecimal.ZERO : dto.getMonto().setScale(2, RoundingMode.HALF_UP);
        if (monto.signum() <= 0) {
            throw new IllegalArgumentException("El monto cotizado debe ser mayor a 0.");
        }
        CotizacionEntity c = new CotizacionEntity();
        c.setRegistro(registro);
        c.setTaller(taller);
        c.setMonto(monto);
        c.setDescripcion(limpiar(dto.getDescripcion()));
        c.setElegida(0);
        c.setFechaRegistro(new Date());
        c.setRegistradoPor(correo == null ? null : usuarioRepo.findByCorreoIgnoreCase(correo).orElse(null));
        repo.save(c);
        return listar(idRegistro);
    }

    @Transactional
    public List<CotizacionDTO> eliminar(Integer idCotizacion) {
        CotizacionEntity c = repo.findById(idCotizacion)
                .orElseThrow(() -> new ResourceNotFoundException("Cotización no encontrada con ID: " + idCotizacion));
        if (c.getElegida() != null && c.getElegida() == 1) {
            throw new IllegalArgumentException("No se puede quitar la cotización elegida. Deshaz la elección primero.");
        }
        Integer idRegistro = c.getRegistro().getIdRegistromantenimiento();
        validarAbierto(c.getRegistro());
        repo.delete(c);
        return listar(idRegistro);
    }

    /** Elige una cotizacion: debe haber al menos dos y, si no es la mas barata, un motivo claro. */
    @Transactional
    public List<CotizacionDTO> elegir(Integer idCotizacion, ElegirCotizacionDTO dto) {
        CotizacionEntity elegida = repo.findById(idCotizacion)
                .orElseThrow(() -> new ResourceNotFoundException("Cotización no encontrada con ID: " + idCotizacion));
        RegistromantenimientoEntity registro = elegida.getRegistro();
        Integer idRegistro = registro.getIdRegistromantenimiento();
        validarAbierto(registro);

        List<CotizacionEntity> todas = repo.delRegistro(idRegistro);
        if (todas.size() < MIN_COTIZACIONES) {
            throw new IllegalArgumentException("Registra al menos " + MIN_COTIZACIONES + " cotizaciones para poder elegir.");
        }
        BigDecimal minimo = minimo(todas);
        String motivo = limpiar(dto == null ? null : dto.getMotivo());
        boolean esLaMasBarata = elegida.getMonto().compareTo(minimo) == 0;
        if (!esLaMasBarata && (motivo == null || motivo.length() < MIN_MOTIVO)) {
            throw new IllegalArgumentException("Esta no es la cotización más barata: explica el motivo (mínimo "
                    + MIN_MOTIVO + " caracteres).");
        }
        for (CotizacionEntity c : todas) {
            boolean es = c.getIdCotizacion().equals(elegida.getIdCotizacion());
            c.setElegida(es ? 1 : 0);
            c.setMotivoEleccion(es && !esLaMasBarata ? motivo : null);
        }
        repo.saveAll(todas);
        registro.setTaller(elegida.getTaller());
        registroRepo.save(registro);
        return listar(idRegistro);
    }

    @Transactional
    public List<CotizacionDTO> deshacerEleccion(Integer idRegistro) {
        RegistromantenimientoEntity registro = registro(idRegistro);
        validarAbierto(registro);
        List<CotizacionEntity> todas = repo.delRegistro(idRegistro);
        for (CotizacionEntity c : todas) {
            c.setElegida(0);
            c.setMotivoEleccion(null);
        }
        repo.saveAll(todas);
        return listar(idRegistro);
    }

    // ------------------------------------------------------------------ internos

    private RegistromantenimientoEntity registro(Integer id) {
        return registroRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Registro de mantenimiento no encontrado con ID: " + id));
    }

    private static void validarAbierto(RegistromantenimientoEntity r) {
        Integer estado = r.getEstadoMantenimiento() == null ? null : r.getEstadoMantenimiento().getIdEstadomantenimiento();
        if (estado != null && estado == ESTADO_COMPLETADO) {
            throw new IllegalArgumentException("El mantenimiento ya está completado: no se pueden cambiar las cotizaciones.");
        }
        if (estado != null && estado == ESTADO_DENEGADO) {
            throw new IllegalArgumentException("Un mantenimiento denegado no admite cotizaciones.");
        }
    }

    private static BigDecimal minimo(List<CotizacionEntity> todas) {
        return todas.stream().map(CotizacionEntity::getMonto).min(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
    }

    private static String limpiar(String texto) {
        String t = texto == null ? null : texto.trim().replaceAll("\\s+", " ");
        return t == null || t.isEmpty() ? null : t;
    }

    private static List<CotizacionDTO> aDTOs(List<CotizacionEntity> lista, Integer idRegistro) {
        BigDecimal minimo = lista.isEmpty() ? null : minimo(lista);
        boolean variasParaComparar = lista.size() >= MIN_COTIZACIONES;
        return lista.stream().map(c -> {
            CotizacionDTO d = new CotizacionDTO();
            d.setIdCotizacion(c.getIdCotizacion());
            d.setIdRegistro(idRegistro);
            d.setIdTaller(c.getTaller().getIdTaller());
            d.setNombreTaller(c.getTaller().getNombretaller());
            d.setMonto(c.getMonto());
            d.setDescripcion(c.getDescripcion());
            d.setElegida(c.getElegida() != null && c.getElegida() == 1);
            d.setMasBarata(variasParaComparar && minimo != null && c.getMonto().compareTo(minimo) == 0);
            d.setMotivoEleccion(c.getMotivoEleccion());
            if (c.getRegistradoPor() != null) {
                d.setRegistradoPor((nvl(c.getRegistradoPor().getNombre()) + " " + nvl(c.getRegistradoPor().getApellido())).trim());
            }
            d.setFechaRegistro(c.getFechaRegistro());
            return d;
        }).collect(Collectors.toList());
    }

    private static String nvl(String s) {
        return s == null ? "" : s;
    }
}
