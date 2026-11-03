package ApiFleetManager.FleetManager.Taller.Service;

import ApiFleetManager.FleetManager.Exception.ResourceNotFoundException;
import ApiFleetManager.FleetManager.Taller.DTO.TallerDTO;
import ApiFleetManager.FleetManager.Taller.Entity.TallerEntity;
import ApiFleetManager.FleetManager.Taller.Repository.TallerRepository;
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
public class TallerService {

    private final TallerRepository repo;

    public TallerService(TallerRepository repo) {
        this.repo = repo;
    }

    @Transactional
    public TallerDTO insertarDatos(@Valid TallerDTO jsonData) {
        if (jsonData == null) {
            throw new IllegalArgumentException("El dato no puede ser nulo");
        }
        TallerEntity entity = convertirAEntity(jsonData);
        TallerEntity entitySave = repo.save(entity);
        return convertirADTO(entitySave);
    }

    public TallerDTO convertirADTO(TallerEntity entitySave) {
        if (entitySave == null) throw new ApiFleetManager.FleetManager.Exception.ResourceNotFoundException("Error al guardar la entidad, el resultado es nulo");
        TallerDTO objDTO = new TallerDTO();
        objDTO.setIdTaller(entitySave.getIdTaller());
        objDTO.setNombretaller(entitySave.getNombretaller());
        objDTO.setDireccion(entitySave.getDireccion());
        objDTO.setResponsable(entitySave.getResponsable());
        objDTO.setTelefonotaller(entitySave.getTelefonotaller());
        return objDTO;
    }

    public TallerEntity convertirAEntity(@Valid TallerDTO jsonData) {
        if (jsonData == null) throw new IllegalArgumentException("El dato proporcionado no puede ser nulo");
        TallerEntity objEntity = new TallerEntity();
        objEntity.setNombretaller(jsonData.getNombretaller());
        objEntity.setDireccion(jsonData.getDireccion());
        objEntity.setResponsable(jsonData.getResponsable());
        objEntity.setTelefonotaller(jsonData.getTelefonotaller());
        return objEntity;
    }

    public List<TallerDTO> listarTodos() {
        List<TallerEntity> entidades = repo.findAll();
        return entidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    public TallerDTO buscarPorId(Integer id) {
        return repo.findById(id)
                .map(this::convertirADTO)
                .orElseThrow(() -> new ResourceNotFoundException("Taller no encontrado con ID: " + id));
    }

    public List<TallerDTO> buscarPorNombre(String nombre) {
        List<TallerEntity> entidades = repo.findByNombretaller(nombre);
        if (entidades.isEmpty()) {
            throw new ResourceNotFoundException("No se encontraron talleres con el nombre: " + nombre);
        }
        return entidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public boolean eliminarInfo(Integer id) {
        if (!repo.existsById(id)) {
            throw new ResourceNotFoundException("Taller no encontrado para eliminar con ID: " + id);
        }
        repo.deleteById(id);
        return true;
    }

    @Transactional
    public TallerDTO actualizarInfo(Integer id, @Valid TallerDTO dto) {
        TallerEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Taller no encontrado para actualizar con ID: " + id));

        entidad.setNombretaller(dto.getNombretaller());
        entidad.setDireccion(dto.getDireccion());
        entidad.setResponsable(dto.getResponsable());
        entidad.setTelefonotaller(dto.getTelefonotaller());
        TallerEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }

    @Transactional
    public TallerDTO actualizarParcial(Integer id, Map<String, Object> campos) {
        TallerEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Taller no encontrado para actualizar con ID: " + id));

        if (campos.containsKey("nombretaller") && campos.get("nombretaller") != null) {
            entidad.setNombretaller((String) campos.get("nombretaller"));
        }
        if (campos.containsKey("direccion") && campos.get("direccion") != null) {
            entidad.setDireccion((String) campos.get("direccion"));
        }
        if (campos.containsKey("responsable") && campos.get("responsable") != null) {
            entidad.setResponsable((String) campos.get("responsable"));
        }
        if (campos.containsKey("telefonotaller") && campos.get("telefonotaller") != null) {
            entidad.setTelefonotaller((String) campos.get("telefonotaller"));
        }

        TallerEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }
}

