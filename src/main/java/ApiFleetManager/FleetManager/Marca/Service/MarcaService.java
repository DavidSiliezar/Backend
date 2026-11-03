package ApiFleetManager.FleetManager.Marca.Service;

import ApiFleetManager.FleetManager.Exception.ResourceNotFoundException;
import ApiFleetManager.FleetManager.Marca.DTO.MarcaDTO;
import ApiFleetManager.FleetManager.Marca.Entity.MarcaEntity;
import ApiFleetManager.FleetManager.Marca.Repository.MarcaRepository;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@Transactional(readOnly = true)
public class MarcaService {

    private final MarcaRepository repo;

    public MarcaService(MarcaRepository repo) {
        this.repo = repo;
    }

    @Transactional
    public MarcaDTO insertarDatos(@Valid MarcaDTO jsonData) {
        if (jsonData == null) {
            throw new IllegalArgumentException("El dato no puede ser nulo");
        }
        MarcaEntity entity = convertirAEntity(jsonData);
        MarcaEntity entitySave = repo.save(entity);
        return convertirADTO(entitySave);
    }

    public MarcaDTO convertirADTO(MarcaEntity entitySave) {
        if (entitySave == null) throw new ApiFleetManager.FleetManager.Exception.ResourceNotFoundException("Error al guardar la entidad, el resultado es nulo");
        MarcaDTO objDTO = new MarcaDTO();
        objDTO.setIdMarca(entitySave.getIdMarca());
        objDTO.setNombremarca(entitySave.getNombremarca());
        return objDTO;
    }

    public MarcaEntity convertirAEntity(@Valid MarcaDTO jsonData) {
        if (jsonData == null) throw new IllegalArgumentException("El dato proporcionado no puede ser nulo");
        MarcaEntity objEntity = new MarcaEntity();
        objEntity.setNombremarca(jsonData.getNombremarca());
        return objEntity;
    }

    public List<MarcaDTO> listarTodos() {
        List<MarcaEntity> entidades = repo.findAll();
        return entidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    public MarcaDTO buscarPorId(Integer id) {
        return repo.findById(id)
                .map(this::convertirADTO)
                .orElseThrow(() -> new ResourceNotFoundException("Marca no encontrada con ID: " + id));
    }

    public List<MarcaDTO> buscarPorNombre(String nombre) {
        List<MarcaEntity> entidades = repo.findByNombremarca(nombre);
        if (entidades.isEmpty()) {
            throw new ResourceNotFoundException("No se encontraron marcas con el nombre: " + nombre);
        }
        return entidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public boolean eliminarInfo(Integer id) {
        if (!repo.existsById(id)) {
            throw new ResourceNotFoundException("Marca no encontrada para eliminar con ID: " + id);
        }
        repo.deleteById(id);
        return true;
    }

    @Transactional
    public MarcaDTO actualizarInfo(Integer id, @Valid MarcaDTO dto) {
        MarcaEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Marca no encontrada para actualizar con ID: " + id));
        entidad.setNombremarca(dto.getNombremarca());
        MarcaEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }

    @Transactional
    public MarcaDTO actualizarParcial(Integer id, Map<String, Object> campos) {
        MarcaEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Marca no encontrada para actualizar con ID: " + id));
        if (campos.containsKey("nombremarca") && campos.get("nombremarca") != null) {
            entidad.setNombremarca((String) campos.get("nombremarca"));
        }
        MarcaEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }
}

