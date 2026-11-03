package ApiFleetManager.FleetManager.Servicios.Service;

import ApiFleetManager.FleetManager.Exception.ResourceNotFoundException;
import ApiFleetManager.FleetManager.Servicios.DTO.ServicioDTO;
import ApiFleetManager.FleetManager.Servicios.Entity.ServicioEntity;
import ApiFleetManager.FleetManager.Servicios.Repository.ServicioRepository;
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
public class ServicioService {

    private final ServicioRepository repo;

    public ServicioService(ServicioRepository repo) {
        this.repo = repo;
    }

    @Transactional
    public ServicioDTO insertarDatos(@Valid ServicioDTO jsonData) {
        if (jsonData == null) {
            throw new IllegalArgumentException("El dato no puede ser nulo");
        }
        ServicioEntity entity = convertirAEntity(jsonData);
        ServicioEntity entitySave = repo.save(entity);
        return convertirADTO(entitySave);
    }

    public ServicioDTO convertirADTO(ServicioEntity entitySave) {
        if (entitySave == null) throw new ApiFleetManager.FleetManager.Exception.ResourceNotFoundException("Error al guardar la entidad, el resultado es nulo");
        ServicioDTO objDTO = new ServicioDTO();
        objDTO.setIdServicio(entitySave.getIdServicio());
        objDTO.setNombremantenimiento(entitySave.getNombremantenimiento());
        objDTO.setCosto(entitySave.getCosto());
        return objDTO;
    }

    public ServicioEntity convertirAEntity(@Valid ServicioDTO jsonData) {
        if (jsonData == null) throw new IllegalArgumentException("El dato proporcionado no puede ser nulo");
        ServicioEntity objEntity = new ServicioEntity();
        objEntity.setNombremantenimiento(jsonData.getNombremantenimiento());
        objEntity.setCosto(jsonData.getCosto());
        return objEntity;
    }

    public List<ServicioDTO> listarTodos() {
        List<ServicioEntity> entidades = repo.findAll();
        return entidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    public ServicioDTO buscarPorId(Integer id) {
        return repo.findById(id)
                .map(this::convertirADTO)
                .orElseThrow(() -> new ResourceNotFoundException("Servicio no encontrado con ID: " + id));
    }

    public List<ServicioDTO> buscarPorNombre(String nombre) {
        List<ServicioEntity> entidades = repo.findByNombremantenimientoContainingIgnoreCase(nombre);
        if (entidades.isEmpty()) {
            throw new ResourceNotFoundException("No se encontraron servicios con el nombre: " + nombre);
        }
        return entidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public boolean eliminarInfo(Integer id) {
        if (!repo.existsById(id)) {
            throw new ResourceNotFoundException("Servicio no encontrado para eliminar con ID: " + id);
        }
        repo.deleteById(id);
        return true;
    }

    @Transactional
    public ServicioDTO actualizarInfo(Integer id, @Valid ServicioDTO dto) {
        ServicioEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Servicio no encontrado para actualizar con ID: " + id));

        entidad.setNombremantenimiento(dto.getNombremantenimiento());
        entidad.setCosto(dto.getCosto());
        ServicioEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }

    @Transactional
    public ServicioDTO actualizarParcial(Integer id, Map<String, Object> campos) {
        ServicioEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Servicio no encontrado para actualizar con ID: " + id));

        if (campos.containsKey("nombremantenimiento") && campos.get("nombremantenimiento") != null) {
            entidad.setNombremantenimiento((String) campos.get("nombremantenimiento"));
        }
        if (campos.containsKey("costo") && campos.get("costo") != null) {
            entidad.setCosto(Double.valueOf(campos.get("costo").toString()));
        }

        ServicioEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }
}

