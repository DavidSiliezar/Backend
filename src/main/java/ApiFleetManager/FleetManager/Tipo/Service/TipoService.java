package ApiFleetManager.FleetManager.Tipo.Service;

import ApiFleetManager.FleetManager.Exception.ResourceNotFoundException;
import ApiFleetManager.FleetManager.Modelo.Repository.ModeloRepository;
import ApiFleetManager.FleetManager.Tipo.DTO.TipoDTO;
import ApiFleetManager.FleetManager.Tipo.Entity.TipoEntity;
import ApiFleetManager.FleetManager.Tipo.Repository.TipoRepository;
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
public class TipoService {

    private final TipoRepository repo;
    private final ModeloRepository modeloRepo;

    public TipoService(TipoRepository repo, ModeloRepository modeloRepo) {
        this.repo = repo;
        this.modeloRepo = modeloRepo;
    }

    @Transactional
    public TipoDTO insertarDatos(@Valid TipoDTO jsonData) {
        if (jsonData == null) {
            throw new IllegalArgumentException("El dato no puede ser nulo");
        }
        TipoEntity entity = convertirAEntity(jsonData);
        TipoEntity entitySave = repo.save(entity);
        return convertirADTO(entitySave);
    }

    public TipoDTO convertirADTO(TipoEntity entitySave) {
        if (entitySave == null) throw new ApiFleetManager.FleetManager.Exception.ResourceNotFoundException("Error al guardar la entidad, el resultado es nulo");
        TipoDTO objDTO = new TipoDTO();
        objDTO.setIdTipo(entitySave.getIdTipo());
        objDTO.setNombretipo(entitySave.getNombretipo());
        if (entitySave.getModelo() != null) {
            objDTO.setFkModelo(entitySave.getModelo().getIdModelo());
            objDTO.setNombreModelo(entitySave.getModelo().getNombremodelo());
            if (entitySave.getModelo().getMarca() != null) {
                objDTO.setNombreMarca(entitySave.getModelo().getMarca().getNombremarca());
            }
        }
        return objDTO;
    }

    public TipoEntity convertirAEntity(@Valid TipoDTO jsonData) {
        if (jsonData == null) throw new IllegalArgumentException("El dato proporcionado no puede ser nulo");
        TipoEntity objEntity = new TipoEntity();
        objEntity.setNombretipo(jsonData.getNombretipo());
        if (jsonData.getFkModelo() != null) {
            objEntity.setModelo(modeloRepo.getReferenceById(jsonData.getFkModelo()));
        }
        return objEntity;
    }

    public List<TipoDTO> listarTodos() {
        List<TipoEntity> entidades = repo.findAll();
        return entidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    public TipoDTO buscarPorId(Integer id) {
        return repo.findById(id)
                .map(this::convertirADTO)
                .orElseThrow(() -> new ResourceNotFoundException("Tipo no encontrado con ID: " + id));
    }

    public List<TipoDTO> buscarPorNombre(String nombre) {
        List<TipoEntity> entidades = repo.findByNombretipo(nombre);
        if (entidades.isEmpty()) {
            throw new ResourceNotFoundException("No se encontraron tipos con el nombre: " + nombre);
        }
        return entidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public boolean eliminarInfo(Integer id) {
        if (!repo.existsById(id)) {
            throw new ResourceNotFoundException("Tipo no encontrado para eliminar con ID: " + id);
        }
        repo.deleteById(id);
        return true;
    }

    @Transactional
    public TipoDTO actualizarInfo(Integer id, @Valid TipoDTO dto) {
        TipoEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tipo no encontrado para actualizar con ID: " + id));
        entidad.setNombretipo(dto.getNombretipo());
        if (dto.getFkModelo() != null) {
            entidad.setModelo(modeloRepo.getReferenceById(dto.getFkModelo()));
        }
        TipoEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }

    @Transactional
    public TipoDTO actualizarParcial(Integer id, Map<String, Object> campos) {
        TipoEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tipo no encontrado para actualizar con ID: " + id));
        if (campos.containsKey("nombretipo") && campos.get("nombretipo") != null) {
            entidad.setNombretipo((String) campos.get("nombretipo"));
        }
        if (campos.containsKey("fkModelo") && campos.get("fkModelo") != null) {
            Integer fkModelo = Integer.valueOf(campos.get("fkModelo").toString());
            entidad.setModelo(modeloRepo.getReferenceById(fkModelo));
        }
        TipoEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }
}

