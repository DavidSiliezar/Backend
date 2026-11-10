package Api.Cocesna.Aseguradora.Service;

import Api.Cocesna.Aseguradora.DTO.AseguradoraDTO;
import Api.Cocesna.Aseguradora.Entity.AseguradoraEntity;
import Api.Cocesna.Aseguradora.Repository.AseguradoraRepository;
import Api.Cocesna.Exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class AseguradoraService {

    private final AseguradoraRepository repo;

    public AseguradoraService(AseguradoraRepository repo) {
        this.repo = repo;
    }

    public List<AseguradoraDTO> listar() {
        return repo.findAllByOrderByNombreAsc().stream().map(AseguradoraService::aDTO).collect(Collectors.toList());
    }

    @Transactional
    public AseguradoraDTO crear(AseguradoraDTO dto) {
        String nombre = limpiar(dto.getNombre());
        repo.findByNombreIgnoreCase(nombre).ifPresent(a -> {
            throw new IllegalArgumentException("Ya existe una aseguradora con el nombre " + a.getNombre());
        });
        AseguradoraEntity e = new AseguradoraEntity();
        copiar(dto, e);
        return aDTO(repo.save(e));
    }

    @Transactional
    public AseguradoraDTO actualizar(Integer id, AseguradoraDTO dto) {
        AseguradoraEntity e = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Aseguradora no encontrada con ID: " + id));
        String nombre = limpiar(dto.getNombre());
        repo.findByNombreIgnoreCase(nombre)
                .filter(otra -> !otra.getIdAseguradora().equals(id))
                .ifPresent(otra -> {
                    throw new IllegalArgumentException("Ya existe una aseguradora con el nombre " + otra.getNombre());
                });
        copiar(dto, e);
        return aDTO(repo.save(e));
    }

    @Transactional
    public void eliminar(Integer id) {
        if (!repo.existsById(id)) {
            throw new ResourceNotFoundException("Aseguradora no encontrada con ID: " + id);
        }
        repo.deleteById(id);
    }

    private static void copiar(AseguradoraDTO dto, AseguradoraEntity e) {
        e.setNombre(limpiar(dto.getNombre()));
        e.setResponsable(limpiar(dto.getResponsable()));
        e.setTelefono(limpiar(dto.getTelefono()));
    }

    private static String limpiar(String texto) {
        return texto == null ? null : texto.trim().replaceAll("\\s+", " ");
    }

    private static AseguradoraDTO aDTO(AseguradoraEntity e) {
        AseguradoraDTO dto = new AseguradoraDTO();
        dto.setIdAseguradora(e.getIdAseguradora());
        dto.setNombre(e.getNombre());
        dto.setResponsable(e.getResponsable());
        dto.setTelefono(e.getTelefono());
        return dto;
    }
}
