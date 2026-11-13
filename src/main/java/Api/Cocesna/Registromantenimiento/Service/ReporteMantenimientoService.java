package Api.Cocesna.Registromantenimiento.Service;

import Api.Cocesna.Config.CloudinaryService;
import Api.Cocesna.Detallemantenimiento.Repository.DetallemantenimientoRepository;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Registromantenimiento.DTO.RegistromantenimientoDTO;
import Api.Cocesna.Registromantenimiento.Entity.RegistromantenimientoEntity;
import Api.Cocesna.Registromantenimiento.Repository.RegistromantenimientoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

/**
 * Imagen del reporte de lo que le hicieron al vehículo. Solo se permite en un mantenimiento correctivo de un
 * solo paquete (un detalle como máximo): con varios paquetes el reporte se detalla en cada uno.
 */
@Slf4j
@Service
public class ReporteMantenimientoService {

    static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final String CARPETA = "mantenimientos/reportes";
    private static final int ESTADO_DENEGADO = 4;

    private final RegistromantenimientoRepository repo;
    private final DetallemantenimientoRepository detalleRepo;
    private final CloudinaryService cloudinary;
    private final RegistromantenimientoService registroService;

    public ReporteMantenimientoService(RegistromantenimientoRepository repo, DetallemantenimientoRepository detalleRepo,
                                       CloudinaryService cloudinary, RegistromantenimientoService registroService) {
        this.repo = repo;
        this.detalleRepo = detalleRepo;
        this.cloudinary = cloudinary;
        this.registroService = registroService;
    }

    @Transactional
    public RegistromantenimientoDTO subir(Integer id, MultipartFile imagen) throws IOException {
        if (imagen == null || imagen.isEmpty()) {
            throw new IllegalArgumentException("Selecciona la imagen del reporte.");
        }
        String tipoArchivo = imagen.getContentType();
        if (tipoArchivo == null || !tipoArchivo.toLowerCase().startsWith("image/")) {
            throw new IllegalArgumentException("El reporte debe ser una imagen (JPG, PNG, etc.).");
        }
        if (imagen.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException("La imagen no puede superar los 5 MB.");
        }
        RegistromantenimientoEntity r = permitido(id);

        Map<String, String> subida = cloudinary.uploadImage(imagen, CARPETA);
        borrarAnterior(r);
        r.setReporteImagen(subida.get("url"));
        r.setReporteImagenPublicId(subida.get("public_id"));
        return registroService.convertirADTO(repo.save(r));
    }

    @Transactional
    public RegistromantenimientoDTO quitar(Integer id) {
        RegistromantenimientoEntity r = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Registro de mantenimiento no encontrado con ID: " + id));
        borrarAnterior(r);
        r.setReporteImagen(null);
        r.setReporteImagenPublicId(null);
        return registroService.convertirADTO(repo.save(r));
    }

    /** El mantenimiento debe ser correctivo, de un solo paquete y no estar denegado. */
    private RegistromantenimientoEntity permitido(Integer id) {
        RegistromantenimientoEntity r = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Registro de mantenimiento no encontrado con ID: " + id));
        String tipo = r.getTipoMantenimiento() == null || r.getTipoMantenimiento().getNombretipom() == null
                ? "" : r.getTipoMantenimiento().getNombretipom().toLowerCase();
        if (!tipo.contains("correctivo")) {
            throw new IllegalArgumentException("La imagen del reporte solo se agrega a mantenimientos correctivos.");
        }
        Integer estado = r.getEstadoMantenimiento() == null ? null : r.getEstadoMantenimiento().getIdEstadomantenimiento();
        if (estado != null && estado == ESTADO_DENEGADO) {
            throw new IllegalArgumentException("Un mantenimiento denegado no admite reporte.");
        }
        if (detalleRepo.listarPorRegistro(id).size() > 1) {
            throw new IllegalArgumentException("La imagen del reporte es solo para correctivos de un solo paquete.");
        }
        return r;
    }

    private void borrarAnterior(RegistromantenimientoEntity r) {
        if (r.getReporteImagenPublicId() == null) return;
        try {
            cloudinary.deleteImage(r.getReporteImagenPublicId());
        } catch (IOException e) {
            log.warn("No se pudo borrar la imagen anterior del reporte {}: {}", r.getReporteImagenPublicId(), e.getMessage());
        }
    }
}
