package ApiFleetManager.FleetManager.Modelo.Service;

import ApiFleetManager.FleetManager.Exception.ResourceNotFoundException;
import ApiFleetManager.FleetManager.Marca.Repository.MarcaRepository;
import ApiFleetManager.FleetManager.Modelo.DTO.ModeloDTO;
import ApiFleetManager.FleetManager.Modelo.Entity.ModeloEntity;
import ApiFleetManager.FleetManager.Modelo.Repository.ModeloRepository;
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
public class ModeloService {

    private final ModeloRepository repo;
    private final MarcaRepository marcaRepo;

    public ModeloService(ModeloRepository repo, MarcaRepository marcaRepo) {
        this.repo = repo;
        this.marcaRepo = marcaRepo;
    }

    @Transactional
    public ModeloDTO insertarDatos(@Valid ModeloDTO jsonData) {
        if (jsonData == null) {
            throw new IllegalArgumentException("El dato no puede ser nulo");
        }
        ModeloEntity entity = convertirAEntity(jsonData);
        ModeloEntity entitySave = repo.save(entity);
        return convertirADTO(entitySave);
    }

    public ModeloDTO convertirADTO(ModeloEntity entitySave) {
        if (entitySave == null) throw new ApiFleetManager.FleetManager.Exception.ResourceNotFoundException("Error al guardar la entidad, el resultado es nulo");
        ModeloDTO objDTO = new ModeloDTO();
        objDTO.setIdModelo(entitySave.getIdModelo());
        objDTO.setNombremodelo(entitySave.getNombremodelo());
        if (entitySave.getMarca() != null) {
            objDTO.setFkMarca(entitySave.getMarca().getIdMarca());
            objDTO.setNombreMarca(entitySave.getMarca().getNombremarca());
        }
        return objDTO;
    }

    public ModeloEntity convertirAEntity(@Valid ModeloDTO jsonData) {
        if (jsonData == null) throw new IllegalArgumentException("El dato proporcionado no puede ser nulo");
        ModeloEntity objEntity = new ModeloEntity();
        objEntity.setNombremodelo(jsonData.getNombremodelo());
        if (jsonData.getFkMarca() != null) {
            objEntity.setMarca(marcaRepo.getReferenceById(jsonData.getFkMarca()));
        }
        return objEntity;
    }

    public List<ModeloDTO> listarTodos() {
        List<ModeloEntity> entidades = repo.findAll();
        return entidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    public ModeloDTO buscarPorId(Integer id) {
        return repo.findById(id)
                .map(this::convertirADTO)
                .orElseThrow(() -> new ResourceNotFoundException("Modelo no encontrado con ID: " + id));
    }

    public List<ModeloDTO> buscarPorNombre(String nombre) {
        List<ModeloEntity> entidades = repo.findByNombremodelo(nombre);
        if (entidades.isEmpty()) {
            throw new ResourceNotFoundException("No se encontraron modelos con el nombre: " + nombre);
        }
        return entidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public boolean eliminarInfo(Integer id) {
        if (!repo.existsById(id)) {
            throw new ResourceNotFoundException("Modelo no encontrado para eliminar con ID: " + id);
        }
        repo.deleteById(id);
        return true;
    }

    @Transactional
    public ModeloDTO actualizarInfo(Integer id, @Valid ModeloDTO dto) {
        ModeloEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Modelo no encontrado para actualizar con ID: " + id));
        entidad.setNombremodelo(dto.getNombremodelo());
        if (dto.getFkMarca() != null) {
            entidad.setMarca(marcaRepo.getReferenceById(dto.getFkMarca()));
        }
        ModeloEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }

    @Transactional
    public ModeloDTO actualizarParcial(Integer id, Map<String, Object> campos) {
        ModeloEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Modelo no encontrado para actualizar con ID: " + id));
        if (campos.containsKey("nombremodelo") && campos.get("nombremodelo") != null) {
            entidad.setNombremodelo((String) campos.get("nombremodelo"));
        }
        if (campos.containsKey("fkMarca") && campos.get("fkMarca") != null) {
            Integer fkMarca = Integer.valueOf(campos.get("fkMarca").toString());
            entidad.setMarca(marcaRepo.getReferenceById(fkMarca));
        }
        ModeloEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }
}

