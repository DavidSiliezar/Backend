package Api.Cocesna.Taller.Service;

import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Taller.DTO.TallerDTO;
import Api.Cocesna.Taller.Entity.TallerEntity;
import Api.Cocesna.Taller.Repository.TallerRepository;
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
        validarDuplicados(jsonData, null);
        TallerEntity entity = convertirAEntity(jsonData);
        TallerEntity entitySave = repo.save(entity);
        return convertirADTO(entitySave);
    }

    public TallerDTO convertirADTO(TallerEntity entitySave) {
        if (entitySave == null) throw new Api.Cocesna.Exception.ResourceNotFoundException("Error al guardar la entidad, el resultado es nulo");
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
        objEntity.setNombretaller(limpiar(jsonData.getNombretaller()));
        objEntity.setDireccion(limpiar(jsonData.getDireccion()));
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

        validarDuplicados(dto, id);
        entidad.setNombretaller(limpiar(dto.getNombretaller()));
        entidad.setDireccion(limpiar(dto.getDireccion()));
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
    private void validarDuplicados(TallerDTO dto, Integer idActual) {
        String nombre = limpiar(dto.getNombretaller());
        String telefono = limpiar(dto.getTelefonotaller());
        for (TallerEntity t : repo.findAll()) {
            if (idActual != null && idActual.equals(t.getIdTaller())) continue;
            if (nombre != null && nombre.equalsIgnoreCase(limpiar(t.getNombretaller()))) {
                throw new IllegalArgumentException("Ya existe un taller con el nombre " + t.getNombretaller());
            }
            if (telefono != null && telefono.equals(limpiar(t.getTelefonotaller()))) {
                throw new IllegalArgumentException("El teléfono " + telefono + " ya está registrado en el taller " + t.getNombretaller());
            }
        }
    }

    private static String limpiar(String texto) {
        if (texto == null) return null;
        String t = texto.trim().replaceAll("\s+", " ");
        return t.isEmpty() ? null : t;
    }
}

