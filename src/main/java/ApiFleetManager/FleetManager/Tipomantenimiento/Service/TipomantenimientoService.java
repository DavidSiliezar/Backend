package ApiFleetManager.FleetManager.Tipomantenimiento.Service;

import ApiFleetManager.FleetManager.Exception.ResourceNotFoundException;
import ApiFleetManager.FleetManager.Tipomantenimiento.DTO.TipomantenimientoDTO;
import ApiFleetManager.FleetManager.Tipomantenimiento.Entity.TipomantenimientoEntity;
import ApiFleetManager.FleetManager.Tipomantenimiento.Repository.TipomantenimientoRepository;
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
public class TipomantenimientoService {

    private final TipomantenimientoRepository repo;

    public TipomantenimientoService(TipomantenimientoRepository repo) {
        this.repo = repo;
    }

    @Transactional
    public TipomantenimientoDTO insertarDatos(@Valid TipomantenimientoDTO jsonData) {
        if (jsonData == null) {
            throw new IllegalArgumentException("El dato no puede ser nulo");
        }
        TipomantenimientoEntity entity = convertirAEntity(jsonData);
        TipomantenimientoEntity entitySave = repo.save(entity);
        return convertirADTO(entitySave);
    }

    public TipomantenimientoDTO convertirADTO(TipomantenimientoEntity entitySave) {
        if (entitySave == null) throw new ApiFleetManager.FleetManager.Exception.ResourceNotFoundException("Error al guardar la entidad, el resultado es nulo");
        TipomantenimientoDTO objDTO = new TipomantenimientoDTO();
        objDTO.setIdTipomantenimiento(entitySave.getIdTipomantenimiento());
        objDTO.setNombretipom(entitySave.getNombretipom());
        return objDTO;
    }

    public TipomantenimientoEntity convertirAEntity(@Valid TipomantenimientoDTO jsonData) {
        if (jsonData == null) throw new IllegalArgumentException("El dato proporcionado no puede ser nulo");
        TipomantenimientoEntity objEntity = new TipomantenimientoEntity();
        objEntity.setNombretipom(jsonData.getNombretipom());
        return objEntity;
    }

    public List<TipomantenimientoDTO> listarTodos() {
        List<TipomantenimientoEntity> entidades = repo.findAll();
        return entidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    public TipomantenimientoDTO buscarPorId(Integer id) {
        return repo.findById(id)
                .map(this::convertirADTO)
                .orElseThrow(() -> new ResourceNotFoundException("Tipo de mantenimiento no encontrado con ID: " + id));
    }

    public List<TipomantenimientoDTO> buscarPorNombre(String nombre) {
        List<TipomantenimientoEntity> entidades = repo.findByNombretipom(nombre);
        if (entidades.isEmpty()) {
            throw new ResourceNotFoundException("No se encontraron tipos de mantenimiento con el nombre: " + nombre);
        }
        return entidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public boolean eliminarInfo(Integer id) {
        if (!repo.existsById(id)) {
            throw new ResourceNotFoundException("Tipo de mantenimiento no encontrado para eliminar con ID: " + id);
        }
        repo.deleteById(id);
        return true;
    }

    @Transactional
    public TipomantenimientoDTO actualizarInfo(Integer id, @Valid TipomantenimientoDTO dto) {
        TipomantenimientoEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tipo de mantenimiento no encontrado para actualizar con ID: " + id));

        entidad.setNombretipom(dto.getNombretipom());
        TipomantenimientoEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }

    @Transactional
    public TipomantenimientoDTO actualizarParcial(Integer id, Map<String, Object> campos) {
        TipomantenimientoEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tipo de mantenimiento no encontrado para actualizar con ID: " + id));

        if (campos.containsKey("nombretipom") && campos.get("nombretipom") != null) {
            entidad.setNombretipom((String) campos.get("nombretipom"));
        }

        TipomantenimientoEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }
}

