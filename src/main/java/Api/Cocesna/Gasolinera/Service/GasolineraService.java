package Api.Cocesna.Gasolinera.Service;

import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Gasolinera.DTO.GasolineraDTO;
import Api.Cocesna.Gasolinera.Entity.GasolineraEntity;
import Api.Cocesna.Gasolinera.Repository.GasolineraRepository;
import Api.Cocesna.Pais.PaisCentroamerica;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** CRUD del catalogo de gasolineras (disponible para Administrador, Tecnico de Mantenimiento y Conductor). */
@Slf4j
@Service
@Transactional(readOnly = true)
public class GasolineraService {

    private final GasolineraRepository repo;
    private final UsuarioRepository usuarioRepo;

    public GasolineraService(GasolineraRepository repo, UsuarioRepository usuarioRepo) {
        this.repo = repo;
        this.usuarioRepo = usuarioRepo;
    }

    public List<GasolineraDTO> listar(boolean soloActivas) {
        Map<Integer, Long> cargas = new HashMap<>();
        for (Object[] fila : repo.contarCargasPorGasolinera()) {
            cargas.put(((Number) fila[0]).intValue(), ((Number) fila[1]).longValue());
        }
        return repo.findAllByOrderByNombreAsc().stream()
                .filter(g -> !soloActivas || g.getActiva() == null || g.getActiva() != 0)
                .map(g -> convertirADTO(g, cargas.getOrDefault(g.getIdGasolinera(), 0L)))
                .collect(Collectors.toList());
    }

    public GasolineraDTO buscarPorId(Integer id) {
        GasolineraEntity g = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Gasolinera no encontrada con ID: " + id));
        return convertirADTO(g, repo.contarCargas(id));
    }

    @Transactional
    public GasolineraDTO crear(GasolineraDTO dto, String correoUsuario) {
        if (dto == null) throw new IllegalArgumentException("Los datos de la gasolinera no pueden ser nulos");
        String nombre = limpiar(dto.getNombre());
        String direccion = limpiar(dto.getDireccion());
        validarDireccion(direccion);
        validarNoDuplicada(nombre, direccion, null);

        GasolineraEntity g = new GasolineraEntity();
        g.setNombre(nombre);
        g.setDireccion(direccion);
        g.setPais(PaisCentroamerica.desdeCodigo(dto.getPais()).name());
        g.setTelefono(limpiar(dto.getTelefono()));
        g.setActiva(dto.getActiva() == null || dto.getActiva() ? 1 : 0);
        g.setFechaCreacion(new Date());
        if (correoUsuario != null) {
            g.setUsuarioCreo(usuarioRepo.findByCorreo(correoUsuario).orElse(null));
        }
        GasolineraEntity guardada = repo.save(g);
        log.info("Gasolinera {} registrada por {}", guardada.getIdGasolinera(), correoUsuario);
        return convertirADTO(guardada, 0L);
    }

    @Transactional
    public GasolineraDTO actualizar(Integer id, GasolineraDTO dto) {
        GasolineraEntity g = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Gasolinera no encontrada con ID: " + id));
        String nombre = limpiar(dto.getNombre());
        String direccion = limpiar(dto.getDireccion());
        if (direccion != null || g.getDireccion() != null) {
            validarDireccion(direccion);
        }
        validarNoDuplicada(nombre, direccion, id);

        g.setNombre(nombre);
        g.setDireccion(direccion);
        if (dto.getPais() != null && !dto.getPais().isBlank()) {
            g.setPais(PaisCentroamerica.desdeCodigo(dto.getPais()).name());
        }
        g.setTelefono(limpiar(dto.getTelefono()));
        if (dto.getActiva() != null) g.setActiva(dto.getActiva() ? 1 : 0);
        return convertirADTO(repo.save(g), repo.contarCargas(id));
    }

    /**
     * Elimina una gasolinera sin cargas asociadas. Si ya tiene cargas se rechaza: hay que desactivarla
     * para conservar el historial (las cargas registradas la siguen mostrando).
     */
    @Transactional
    public void eliminar(Integer id) {
        GasolineraEntity g = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Gasolinera no encontrada con ID: " + id));
        long cargas = repo.contarCargas(id);
        if (cargas > 0) {
            throw new IllegalArgumentException("No se puede eliminar: tiene " + cargas
                    + " carga(s) de combustible registradas. Desactívala para conservar el historial.");
        }
        repo.delete(g);
    }

    // ------------------------------------------------------------------ internos

    private static final int DIRECCION_MINIMA = 5;

    private static void validarDireccion(String direccion) {
        if (direccion == null || direccion.length() < DIRECCION_MINIMA) {
            throw new IllegalArgumentException("La dirección de la gasolinera es obligatoria (mínimo " + DIRECCION_MINIMA + " caracteres).");
        }
    }

    private void validarNoDuplicada(String nombre, String direccion, Integer idActual) {
        if (nombre == null) throw new IllegalArgumentException("El nombre de la gasolinera es obligatorio");
        if (direccion == null) return;
        String nombreNorm = normalizar(nombre);
        String direccionNorm = normalizar(direccion);
        boolean existe = repo.findAllByOrderByNombreAsc().stream()
                .filter(g -> idActual == null || !g.getIdGasolinera().equals(idActual))
                .anyMatch(g -> normalizar(g.getNombre()).equals(nombreNorm) && normalizar(g.getDireccion()).equals(direccionNorm));
        if (existe) {
            throw new IllegalArgumentException("Ya existe una gasolinera con ese nombre y dirección.");
        }
    }

    private static String normalizar(String texto) {
        if (texto == null) return "";
        String sinTildes = java.text.Normalizer.normalize(texto, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return sinTildes.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static String limpiar(String texto) {
        if (texto == null) return null;
        String t = texto.trim().replaceAll("\\s+", " ");
        return t.isEmpty() ? null : t;
    }

    private GasolineraDTO convertirADTO(GasolineraEntity g, long totalCargas) {
        GasolineraDTO dto = new GasolineraDTO();
        dto.setIdGasolinera(g.getIdGasolinera());
        dto.setNombre(g.getNombre());
        dto.setDireccion(g.getDireccion());
        dto.setPais(g.getPais());
        dto.setTelefono(g.getTelefono());
        dto.setActiva(g.getActiva() == null || g.getActiva() != 0);
        dto.setFechaCreacion(g.getFechaCreacion());
        dto.setTotalCargas(totalCargas);
        if (g.getUsuarioCreo() != null) {
            dto.setCreadaPor((g.getUsuarioCreo().getNombre() + " " + g.getUsuarioCreo().getApellido()).trim());
        }
        return dto;
    }
}
