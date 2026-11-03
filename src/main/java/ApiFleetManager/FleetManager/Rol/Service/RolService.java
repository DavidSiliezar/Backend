package ApiFleetManager.FleetManager.Rol.Service;

import ApiFleetManager.FleetManager.Exception.ResourceNotFoundException;
import ApiFleetManager.FleetManager.Rol.DTO.RolDTO;
import ApiFleetManager.FleetManager.Rol.Entity.RolEntity;
import ApiFleetManager.FleetManager.Rol.Repository.RolRepository;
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
public class RolService {

    private final RolRepository repo;

    public RolService(RolRepository repo) {
        this.repo = repo;
    }

    @Transactional
    public RolDTO insertarDatos(@Valid RolDTO jsonData) {
        if (jsonData == null) {
            throw new IllegalArgumentException("El dato no puede ser nulo");
        }
        RolEntity entity = convertirAEntity(jsonData);
        RolEntity entitySave = repo.save(entity);
        return convertirADTO(entitySave);
    }

    public RolDTO convertirADTO(RolEntity entitySave) {
        if (entitySave == null) throw new ApiFleetManager.FleetManager.Exception.ResourceNotFoundException("Error al guardar la entidad, el resultado es nulo");
        RolDTO objDTO = new RolDTO();
        objDTO.setIdRol(entitySave.getIdRol());
        objDTO.setNombrerol(entitySave.getNombrerol());
        return objDTO;
    }

    public RolEntity convertirAEntity(@Valid RolDTO jsonData) {
        if (jsonData == null) throw new IllegalArgumentException("El dato proporcionado no puede ser nulo");
        RolEntity objEntity = new RolEntity();
        objEntity.setNombrerol(jsonData.getNombrerol());
        return objEntity;
    }

    public List<RolDTO> listarTodos() {
        List<RolEntity> entidades = repo.findAll();
        return entidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    public RolDTO buscarPorId(Integer id) {
        return repo.findById(id)
                .map(this::convertirADTO)
                .orElseThrow(() -> new ResourceNotFoundException("Rol no encontrado con ID: " + id));
    }

    public List<RolDTO> buscarPorNombre(String nombre) {
        List<RolEntity> entidades = repo.findByNombrerol(nombre);
        if (entidades.isEmpty()) {
            throw new ResourceNotFoundException("No se encontraron roles con el nombre: " + nombre);
        }
        return entidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public boolean eliminarInfo(Integer id) {
        if (!repo.existsById(id)) {
            throw new ResourceNotFoundException("Rol no encontrado para eliminar con ID: " + id);
        }
        repo.deleteById(id);
        return true;
    }

    @Transactional
    public RolDTO actualizarInfo(Integer id, @Valid RolDTO dto) {
        RolEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Rol no encontrado para actualizar con ID: " + id));
        entidad.setNombrerol(dto.getNombrerol());
        RolEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }

    @Transactional
    public RolDTO actualizarParcial(Integer id, Map<String, Object> campos) {
        RolEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Rol no encontrado para actualizar con ID: " + id));
        if (campos.containsKey("nombrerol") && campos.get("nombrerol") != null) {
            entidad.setNombrerol((String) campos.get("nombrerol"));
        }
        RolEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }
}

