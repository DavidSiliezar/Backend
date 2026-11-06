package ApiFleetManager.FleetManager.Falla.Service;

import ApiFleetManager.FleetManager.Asignacionvehiculo.Entity.AsignacionvehiculoEntity;
import ApiFleetManager.FleetManager.Asignacionvehiculo.Repository.AsignacionvehiculoRepository;
import ApiFleetManager.FleetManager.Config.CloudinaryService;
import ApiFleetManager.FleetManager.Exception.ResourceNotFoundException;
import ApiFleetManager.FleetManager.Falla.DTO.CategoriaFallaDTO;
import ApiFleetManager.FleetManager.Falla.DTO.FallaDTO;
import ApiFleetManager.FleetManager.Falla.DTO.FallaEstadoDTO;
import ApiFleetManager.FleetManager.Falla.DTO.FallaResumenDTO;
import ApiFleetManager.FleetManager.Falla.Entity.CategoriaFallaEntity;
import ApiFleetManager.FleetManager.Falla.Entity.FallaEntity;
import ApiFleetManager.FleetManager.Falla.Repository.CategoriaFallaRepository;
import ApiFleetManager.FleetManager.Falla.Repository.FallaRepository;
import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Usuario.Repository.UsuarioRepository;
import ApiFleetManager.FleetManager.Vehiculo.Entity.VehiculoEntity;
import ApiFleetManager.FleetManager.Vehiculo.Repository.VehiculoRepository;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@Transactional(readOnly = true)
public class FallaService {

    /** Categorías iniciales: siempre válidas aunque el catálogo aún no esté cargado en la base. */
    public static final Set<String> CATEGORIAS_BASE = Set.of("MOTOR", "FRENOS", "LLANTAS", "ELECTRICA", "TRANSMISION", "OTRO");
    public static final Set<String> GRAVEDADES = Set.of("BAJA", "MEDIA", "ALTA", "CRITICA");
    public static final Set<String> ESTADOS = Set.of("PENDIENTE", "EN_REVISION", "RESUELTA", "DESCARTADA");
    private static final Set<String> ESTADOS_ABIERTOS = Set.of("PENDIENTE", "EN_REVISION");
    private static final Set<String> GRAVEDADES_ALTAS = Set.of("ALTA", "CRITICA");
    /** Asignaciones que ya no son un vehículo vigente del conductor (historial) o que solo sirven para tickets de combustible. */
    private static final Set<String> OBSERVACIONES_NO_VIGENTES = Set.of("HISTORIAL_VEHICULO", "TICKET_COMBUSTIBLE");
    private static final ZoneId ZONA = ZoneId.of("America/El_Salvador");
    private static final long TAMANO_MAX_FOTO = 10L * 1024 * 1024;

    private final FallaRepository repo;
    private final UsuarioRepository usuarioRepo;
    private final VehiculoRepository vehiculoRepo;
    private final AsignacionvehiculoRepository asignacionRepo;
    private final CloudinaryService cloudinaryService;
    private final CategoriaFallaRepository categoriaRepo;

    public FallaService(FallaRepository repo, UsuarioRepository usuarioRepo, VehiculoRepository vehiculoRepo,
                        AsignacionvehiculoRepository asignacionRepo, CloudinaryService cloudinaryService,
                        CategoriaFallaRepository categoriaRepo) {
        this.repo = repo;
        this.usuarioRepo = usuarioRepo;
        this.vehiculoRepo = vehiculoRepo;
        this.asignacionRepo = asignacionRepo;
        this.cloudinaryService = cloudinaryService;
        this.categoriaRepo = categoriaRepo;
    }

    // ------------------------------------------------------------- categorías

    public List<CategoriaFallaDTO> listarCategorias() {
        List<CategoriaFallaDTO> lista = new ArrayList<>();
        categoriaRepo.findAllByOrderByIdCategoriaAsc().forEach(c -> lista.add(new CategoriaFallaDTO(c.getClave(), c.getNombre())));
        return lista;
    }

    /**
     * Elimina una categoría creada por el usuario. Las iniciales no se eliminan (siempre son válidas) y una categoría
     * que ya tiene fallas tampoco, para no dejar reportes con una categoría que ya no existe en el catálogo.
     */
    @Transactional
    public void eliminarCategoria(String clave) {
        String k = clave == null ? "" : clave.trim().toUpperCase(Locale.ROOT);
        if (CATEGORIAS_BASE.contains(k)) {
            throw new IllegalArgumentException("Las categorías iniciales no se pueden eliminar.");
        }
        CategoriaFallaEntity categoria = categoriaRepo.findByClave(k)
                .orElseThrow(() -> new ResourceNotFoundException("Categoría no encontrada: " + clave));
        long enUso = repo.countByCategoria(k);
        if (enUso > 0) {
            throw new IllegalArgumentException("No se puede eliminar «" + categoria.getNombre() + "»: "
                    + enUso + (enUso == 1 ? " falla la usa" : " fallas la usan") + ".");
        }
        categoriaRepo.delete(categoria);
    }

    @Transactional
    public CategoriaFallaDTO crearCategoria(String nombre) {
        String limpio = nombre == null ? "" : nombre.trim().replaceAll("\\s+", " ");
        if (limpio.length() < 2 || limpio.length() > 50) {
            throw new IllegalArgumentException("El nombre de la categoría debe tener entre 2 y 50 caracteres.");
        }
        String clave = claveDeCategoria(limpio);
        if (clave.length() < 2) {
            throw new IllegalArgumentException("El nombre de la categoría debe incluir letras o números.");
        }
        if (CATEGORIAS_BASE.contains(clave) || categoriaRepo.existsByClave(clave)) {
            throw new IllegalArgumentException("Ya existe una categoría con ese nombre.");
        }
        CategoriaFallaEntity c = new CategoriaFallaEntity();
        c.setClave(clave);
        c.setNombre(limpio);
        c.setFechaCreacion(ahora());
        categoriaRepo.save(c);
        return new CategoriaFallaDTO(c.getClave(), c.getNombre());
    }

    /** "Suspensión delantera" -> "SUSPENSION_DELANTERA" (mayúsculas, sin tildes, máximo 30 caracteres). */
    public static String claveDeCategoria(String nombre) {
        String sinTildes = Normalizer.normalize(nombre, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String clave = sinTildes.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_").replaceAll("^_+|_+$", "");
        return clave.length() > 30 ? clave.substring(0, 30).replaceAll("_+$", "") : clave;
    }

    private String validarCategoria(String valor) {
        String v = valor == null ? "" : valor.trim().toUpperCase(Locale.ROOT);
        if (v.isEmpty() || !(CATEGORIAS_BASE.contains(v) || categoriaRepo.existsByClave(v))) {
            throw new IllegalArgumentException("Valor de categoría no válido: " + valor);
        }
        return v;
    }

    // ------------------------------------------------------------------ crear

    @Transactional
    public FallaDTO crear(FallaDTO dto, MultipartFile foto, String correo) throws IOException {
        UsuarioEntity usuario = usuarioActual(correo);
        VehiculoEntity vehiculo = vehiculoRepo.findById(dto.getFkVehiculo())
                .orElseThrow(() -> new ResourceNotFoundException("Vehículo no encontrado con ID: " + dto.getFkVehiculo()));

        // Un conductor solo puede reportar fallas de los vehículos que tiene asignados.
        if (!esAdministrador(usuario)) {
            boolean asignado = asignacionRepo.findByUsuarioId(usuario.getIdUsuario()).stream()
                    .filter(a -> a.getObservaciones() == null || !OBSERVACIONES_NO_VIGENTES.contains(a.getObservaciones()))
                    .map(AsignacionvehiculoEntity::getVehiculo)
                    .anyMatch(v -> v != null && v.getIdVehiculo().equals(vehiculo.getIdVehiculo()));
            if (!asignado) {
                throw new AccessDeniedException("Solo puedes reportar fallas de los vehículos que tienes asignados.");
            }
        }

        FallaEntity entity = new FallaEntity();
        entity.setVehiculo(vehiculo);
        entity.setUsuario(usuario);
        entity.setCategoria(validarCategoria(dto.getCategoria()));
        entity.setGravedad(normalizar(dto.getGravedad(), GRAVEDADES, "gravedad"));
        entity.setDescripcion(dto.getDescripcion().trim());
        entity.setKilometraje(dto.getKilometraje());
        entity.setEstado("PENDIENTE");
        entity.setFechaReporte(ahora());

        if (foto != null && !foto.isEmpty()) {
            validarFoto(foto);
            Map<String, String> subida = cloudinaryService.uploadImage(foto, "fallas");
            entity.setImagen(subida.get("url"));
            entity.setImagenPublicId(subida.get("public_id"));
        }
        try {
            return convertirADTO(repo.save(entity));
        } catch (RuntimeException e) {
            // Si no se pudo guardar el reporte no debe quedar la foto huérfana en Cloudinary.
            if (entity.getImagenPublicId() != null) {
                try {
                    cloudinaryService.deleteImage(entity.getImagenPublicId());
                } catch (IOException ignorada) {
                    log.warn("No se pudo borrar la imagen {} tras un error al guardar la falla", entity.getImagenPublicId());
                }
            }
            throw e;
        }
    }

    /** Hora local de la operación (El Salvador, UTC-6 sin horario de verano), no la del servidor que puede estar en UTC. */
    static LocalDateTime ahora() {
        return LocalDateTime.now(ZONA);
    }

    // ---------------------------------------------------------------- lectura

    public List<FallaDTO> listarPropias(String correo) {
        UsuarioEntity usuario = usuarioActual(correo);
        return repo.findByUsuarioId(usuario.getIdUsuario()).stream().map(this::convertirADTO).toList();
    }

    public Page<FallaDTO> listar(int page, int size, String estado, String gravedad, String categoria,
                                 Integer idVehiculo, LocalDate desde, LocalDate hasta, String q) {
        Specification<FallaEntity> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (hayTexto(estado)) p.add(cb.equal(root.get("estado"), estado.trim().toUpperCase(Locale.ROOT)));
            if (hayTexto(gravedad)) p.add(cb.equal(root.get("gravedad"), gravedad.trim().toUpperCase(Locale.ROOT)));
            if (hayTexto(categoria)) p.add(cb.equal(root.get("categoria"), categoria.trim().toUpperCase(Locale.ROOT)));
            if (idVehiculo != null) p.add(cb.equal(root.get("vehiculo").get("idVehiculo"), idVehiculo));
            if (desde != null) p.add(cb.greaterThanOrEqualTo(root.<LocalDateTime>get("fechaReporte"), desde.atStartOfDay()));
            if (hasta != null) p.add(cb.lessThan(root.<LocalDateTime>get("fechaReporte"), hasta.plusDays(1).atStartOfDay()));
            if (hayTexto(q)) {
                // Se escapan % y _ para que el texto escrito se busque literalmente; el carácter de escape es explícito
                // porque sin él algunos dialectos generan "ESCAPE ''", que en Oracle es inválido.
                String like = "%" + q.trim().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                var vehiculo = root.join("vehiculo", JoinType.LEFT);
                var usuario = root.join("usuario", JoinType.LEFT);
                p.add(cb.or(
                        cb.like(cb.lower(root.<String>get("descripcion")), like, '\\'),
                        cb.like(cb.lower(vehiculo.<String>get("placa")), like, '\\'),
                        cb.like(cb.lower(usuario.<String>get("nombre")), like, '\\'),
                        cb.like(cb.lower(usuario.<String>get("apellido")), like, '\\')));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
        PageRequest pageable = PageRequest.of(Math.max(page, 0), size,
                Sort.by(Sort.Order.desc("fechaReporte"), Sort.Order.desc("idFalla")));
        return repo.findAll(spec, pageable).map(this::convertirADTO);
    }

    /** Detalle: admin/técnico ven cualquiera; el conductor solo las que reportó. */
    public FallaDTO buscarPorId(Integer id, String correo, boolean puedeVerTodas) {
        FallaEntity f = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Falla no encontrada con ID: " + id));
        if (!puedeVerTodas) {
            UsuarioEntity usuario = usuarioActual(correo);
            if (f.getUsuario() == null || !f.getUsuario().getIdUsuario().equals(usuario.getIdUsuario())) {
                throw new AccessDeniedException("No tienes acceso a este reporte.");
            }
        }
        return convertirADTO(f);
    }

    public FallaResumenDTO resumen() {
        return new FallaResumenDTO(
                repo.count(),
                repo.countByEstado("PENDIENTE"),
                repo.countByEstado("EN_REVISION"),
                repo.countByEstado("RESUELTA"),
                repo.countByEstado("DESCARTADA"),
                repo.countByEstadoInAndGravedadIn(ESTADOS_ABIERTOS, GRAVEDADES_ALTAS));
    }

    // ----------------------------------------------------------------- estado

    @Transactional
    public FallaDTO cambiarEstado(Integer id, FallaEstadoDTO body, String correo) {
        FallaEntity f = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Falla no encontrada con ID: " + id));
        String nuevoEstado = normalizar(body.getEstado(), ESTADOS, "estado");
        String nota = hayTexto(body.getNotaResolucion()) ? body.getNotaResolucion().trim() : null;
        if (("RESUELTA".equals(nuevoEstado) || "DESCARTADA".equals(nuevoEstado)) && nota == null && !hayTexto(f.getNotaResolucion())) {
            throw new IllegalArgumentException("Indica una nota de resolución al marcar la falla como resuelta o descartada.");
        }
        f.setEstado(nuevoEstado);
        if (nota != null) f.setNotaResolucion(nota);
        f.setResponsable(usuarioActual(correo));
        f.setFechaActualizacion(ahora());
        return convertirADTO(repo.save(f));
    }

    // ---------------------------------------------------------------- helpers

    private UsuarioEntity usuarioActual(String correo) {
        return usuarioRepo.findByCorreoIgnoreCase(correo)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado: " + correo));
    }

    private boolean esAdministrador(UsuarioEntity u) {
        return u.getRol() != null && u.getRol().getNombrerol() != null
                && u.getRol().getNombrerol().equalsIgnoreCase("Administrador");
    }

    private static boolean hayTexto(String s) {
        return s != null && !s.isBlank();
    }

    private static String normalizar(String valor, Set<String> permitidos, String campo) {
        String v = valor == null ? "" : valor.trim().toUpperCase(Locale.ROOT);
        if (!permitidos.contains(v)) {
            throw new IllegalArgumentException("Valor de " + campo + " no válido: " + valor);
        }
        return v;
    }

    private static void validarFoto(MultipartFile foto) {
        String tipo = foto.getContentType();
        if (tipo == null || !tipo.toLowerCase(Locale.ROOT).startsWith("image/")) {
            throw new IllegalArgumentException("El archivo adjunto debe ser una imagen.");
        }
        if (foto.getSize() > TAMANO_MAX_FOTO) {
            throw new IllegalArgumentException("La imagen supera el tamaño máximo de 10 MB.");
        }
    }

    public FallaDTO convertirADTO(FallaEntity e) {
        FallaDTO d = new FallaDTO();
        d.setIdFalla(e.getIdFalla());
        d.setCategoria(e.getCategoria());
        d.setGravedad(e.getGravedad());
        d.setDescripcion(e.getDescripcion());
        d.setKilometraje(e.getKilometraje());
        d.setImagen(e.getImagen());
        d.setEstado(e.getEstado());
        d.setNotaResolucion(e.getNotaResolucion());
        d.setFechaReporte(e.getFechaReporte());
        d.setFechaActualizacion(e.getFechaActualizacion());
        VehiculoEntity v = e.getVehiculo();
        if (v != null) {
            d.setFkVehiculo(v.getIdVehiculo());
            d.setPlacaVehiculo(v.getPlaca());
            if (v.getTipo() != null && v.getTipo().getModelo() != null) {
                var modelo = v.getTipo().getModelo();
                String marca = modelo.getMarca() != null ? modelo.getMarca().getNombremarca() : "";
                d.setDescripcionVehiculo((marca + " " + modelo.getNombremodelo()).trim());
            }
        }
        if (e.getUsuario() != null) {
            d.setFkUsuario(e.getUsuario().getIdUsuario());
            d.setNombreConductor(nombreCompleto(e.getUsuario()));
        }
        if (e.getResponsable() != null) {
            d.setFkResponsable(e.getResponsable().getIdUsuario());
            d.setNombreResponsable(nombreCompleto(e.getResponsable()));
        }
        return d;
    }

    private static String nombreCompleto(UsuarioEntity u) {
        return ((u.getNombre() == null ? "" : u.getNombre()) + " " + (u.getApellido() == null ? "" : u.getApellido())).trim();
    }
}
