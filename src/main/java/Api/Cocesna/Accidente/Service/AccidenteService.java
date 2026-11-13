package Api.Cocesna.Accidente.Service;

import Api.Cocesna.Accidente.DTO.AccidenteDTO;
import Api.Cocesna.Accidente.Entity.AccidenteEntity;
import Api.Cocesna.Accidente.Repository.AccidenteRepository;
import Api.Cocesna.Config.CloudinaryService;
import org.springframework.web.multipart.MultipartFile;
import Api.Cocesna.Asignacionvehiculo.Repository.AsignacionvehiculoRepository;
import Api.Cocesna.Exception.ResourceNotFoundException;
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
public class AccidenteService {

    private final AccidenteRepository repo;
    private final AsignacionvehiculoRepository asignacionRepo;
    private final CloudinaryService cloudinaryService;

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager em;

    public AccidenteService(AccidenteRepository repo, AsignacionvehiculoRepository asignacionRepo, CloudinaryService cloudinaryService) {
        this.repo = repo;
        this.asignacionRepo = asignacionRepo;
        this.cloudinaryService = cloudinaryService;
    }

    private static final int DESCRIPCION_MINIMA = 20;

    private static void validarDescripcion(String nueva, String actual) {
        if (nueva != null && actual != null && nueva.trim().equals(actual.trim())) {
            return;
        }
        String texto = nueva == null ? "" : nueva.trim().replaceAll("\\s+", " ");
        if (texto.length() < DESCRIPCION_MINIMA) {
            throw new IllegalArgumentException("La descripción del siniestro debe tener al menos " + DESCRIPCION_MINIMA + " caracteres para detallar lo sucedido.");
        }
    }

    @Transactional
    public AccidenteDTO insertarDatos(@Valid AccidenteDTO jsonData, MultipartFile foto) throws java.io.IOException {
        if (jsonData == null) {
            throw new IllegalArgumentException("El dato no puede ser nulo");
        }
        validarDescripcion(jsonData.getDescripcion(), null);
        if (jsonData.getPoliza() != null && repo.existsByPoliza(jsonData.getPoliza())) {
            throw new IllegalArgumentException("La poliza ingresada ya se encuentra registrada en otro accidente.");
        }
        AccidenteEntity entity = convertirAEntity(jsonData);
        if (foto != null && !foto.isEmpty()) {
            java.util.Map<String, String> uploadResult = cloudinaryService.uploadImage(foto, "accidentes");
            entity.setImagen(uploadResult.get("url"));
            entity.setImagenPublicId(uploadResult.get("public_id"));
        }
        AccidenteEntity entitySave = repo.save(entity);
        return convertirADTO(entitySave);
    }

    public AccidenteDTO convertirADTO(AccidenteEntity entitySave) {
        if (entitySave == null) throw new Api.Cocesna.Exception.ResourceNotFoundException("Error al guardar la entidad, el resultado es nulo");
        AccidenteDTO objDTO = new AccidenteDTO();
        objDTO.setIdAccidente(entitySave.getIdAccidente());
        objDTO.setFechaaccidente(entitySave.getFechaaccidente());
        objDTO.setLugar(entitySave.getLugar());
        objDTO.setDescripcion(entitySave.getDescripcion());
        objDTO.setImagen(entitySave.getImagen());
        objDTO.setImagenPublicId(entitySave.getImagenPublicId());
        objDTO.setGravedad(entitySave.getGravedad());
        objDTO.setAseguradora(entitySave.getAseguradora());
        objDTO.setPoliza(entitySave.getPoliza());
        objDTO.setEstado(entitySave.getEstado());
        if (entitySave.getAsignacion() != null) {
            objDTO.setFkAsignacion(entitySave.getAsignacion().getIdAsignacion());
        }
        // Vehiculo y conductor: primero los directos; los accidentes antiguos los tienen por la asignacion.
        Api.Cocesna.Vehiculo.Entity.VehiculoEntity vehiculo = entitySave.getVehiculo() != null ? entitySave.getVehiculo()
                : (entitySave.getAsignacion() != null ? entitySave.getAsignacion().getVehiculo() : null);
        Api.Cocesna.Usuario.Entity.UsuarioEntity conductor = entitySave.getUsuario() != null ? entitySave.getUsuario()
                : (entitySave.getAsignacion() != null ? entitySave.getAsignacion().getUsuario() : null);
        if (vehiculo != null) {
            objDTO.setFkVehiculo(vehiculo.getIdVehiculo());
            objDTO.setPlacaVehiculo(vehiculo.getPlaca());
        }
        if (conductor != null) {
            objDTO.setFkUsuario(conductor.getIdUsuario());
            objDTO.setNombreConductor(conductor.getNombre() + " " + conductor.getApellido());
            objDTO.setCorreoConductor(conductor.getCorreo());
            objDTO.setTelefonoConductor(conductor.getTelefono());
            objDTO.setDuiConductor(conductor.getDui());
            objDTO.setCarnetConductor(conductor.getCarnet());
            objDTO.setPaisConductor(conductor.getPais());
            objDTO.setImagenConductor(conductor.getImagen());
            objDTO.setConductorActivo(conductor.getActivo() == null || conductor.getActivo() != 0);
        }
        return objDTO;
    }

    public AccidenteEntity convertirAEntity(@Valid AccidenteDTO jsonData) {
        if (jsonData == null) throw new IllegalArgumentException("El dato proporcionado no puede ser nulo");
        AccidenteEntity objEntity = new AccidenteEntity();
        objEntity.setFechaaccidente(jsonData.getFechaaccidente());
        objEntity.setLugar(jsonData.getLugar());
        objEntity.setDescripcion(jsonData.getDescripcion());
        objEntity.setImagen(jsonData.getImagen());
        objEntity.setImagenPublicId(jsonData.getImagenPublicId());
        objEntity.setGravedad(jsonData.getGravedad() != null ? jsonData.getGravedad() : "Leve");
        objEntity.setAseguradora(jsonData.getAseguradora() != null ? jsonData.getAseguradora() : "Aseguradora Central");
        objEntity.setPoliza(jsonData.getPoliza() != null ? jsonData.getPoliza() : "POL-0001");
        objEntity.setEstado(jsonData.getEstado() != null ? jsonData.getEstado() : "En Proceso");
        if (jsonData.getFkAsignacion() != null) {
            objEntity.setAsignacion(asignacionRepo.getReferenceById(jsonData.getFkAsignacion()));
        }
        asignarVehiculoYConductor(objEntity, jsonData);
        return objEntity;
    }

    /** Sin vehiculo asignado: el accidente se liga directo al vehiculo (y al conductor) que vienen en la peticion. */
    private void asignarVehiculoYConductor(AccidenteEntity entidad, AccidenteDTO dto) {
        if (dto.getFkVehiculo() != null) {
            entidad.setVehiculo(em.getReference(Api.Cocesna.Vehiculo.Entity.VehiculoEntity.class, dto.getFkVehiculo()));
        }
        if (dto.getFkUsuario() != null) {
            entidad.setUsuario(em.getReference(Api.Cocesna.Usuario.Entity.UsuarioEntity.class, dto.getFkUsuario()));
        }
    }

    public org.springframework.data.domain.Page<AccidenteDTO> listarTodos(int page, int size, String sort) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size, org.springframework.data.domain.Sort.by(sort));
        org.springframework.data.domain.Page<AccidenteEntity> entidades = repo.findAll(pageable);
        return entidades.map(this::convertirADTO);
    }

    public AccidenteDTO buscarPorId(Integer id) {
        return repo.findById(id)
                .map(this::convertirADTO)
                .orElseThrow(() -> new ResourceNotFoundException("Accidente no encontrado con ID: " + id));
    }

    @Transactional
    public boolean eliminarInfo(Integer id) {
        if (!repo.existsById(id)) {
            throw new ResourceNotFoundException("Accidente no encontrado para eliminar con ID: " + id);
        }
        AccidenteEntity entidad = repo.findById(id).get();
        if (entidad.getImagenPublicId() != null) {
            try {
                cloudinaryService.deleteImage(entidad.getImagenPublicId());
            } catch(java.io.IOException ignored) {}
        }
        repo.deleteById(id);
        return true;
    }

    @Transactional
    public AccidenteDTO actualizarInfo(Integer id, @Valid AccidenteDTO dto, MultipartFile foto) throws java.io.IOException {
        AccidenteEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Accidente no encontrado para actualizar con ID: " + id));

        validarDescripcion(dto.getDescripcion(), entidad.getDescripcion());
        entidad.setFechaaccidente(dto.getFechaaccidente());
        entidad.setLugar(dto.getLugar());
        entidad.setDescripcion(dto.getDescripcion());
        entidad.setImagen(dto.getImagen());
        if (foto != null && !foto.isEmpty()) {
            if (entidad.getImagenPublicId() != null) {
                cloudinaryService.deleteImage(entidad.getImagenPublicId());
            }
            java.util.Map<String, String> uploadResult = cloudinaryService.uploadImage(foto, "accidentes");
            entidad.setImagen(uploadResult.get("url"));
            entidad.setImagenPublicId(uploadResult.get("public_id"));
        }
        if(dto.getGravedad() != null) entidad.setGravedad(dto.getGravedad());
        if(dto.getAseguradora() != null) entidad.setAseguradora(dto.getAseguradora());
        if(dto.getPoliza() != null) {
            if (!dto.getPoliza().equals(entidad.getPoliza()) && repo.existsByPoliza(dto.getPoliza())) {
                throw new IllegalArgumentException("La poliza ingresada ya se encuentra registrada en otro accidente.");
            }
            entidad.setPoliza(dto.getPoliza());
        }
        if(dto.getEstado() != null) entidad.setEstado(dto.getEstado());
        if (dto.getFkAsignacion() != null) {
            entidad.setAsignacion(asignacionRepo.getReferenceById(dto.getFkAsignacion()));
        }
        asignarVehiculoYConductor(entidad, dto);
        AccidenteEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }

    @Transactional
    public AccidenteDTO actualizarParcial(Integer id, Map<String, Object> campos) {
        AccidenteEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Accidente no encontrado para actualizar con ID: " + id));

        if (campos.containsKey("lugar") && campos.get("lugar") != null) {
            entidad.setLugar((String) campos.get("lugar"));
        }
        if (campos.containsKey("descripcion") && campos.get("descripcion") != null) {
            validarDescripcion((String) campos.get("descripcion"), entidad.getDescripcion());
            entidad.setDescripcion((String) campos.get("descripcion"));
        }
        if (campos.containsKey("imagen") && campos.get("imagen") != null) {
            entidad.setImagen((String) campos.get("imagen"));
        }
        if (campos.containsKey("gravedad") && campos.get("gravedad") != null) {
            entidad.setGravedad((String) campos.get("gravedad"));
        }
        if (campos.containsKey("aseguradora") && campos.get("aseguradora") != null) {
            entidad.setAseguradora((String) campos.get("aseguradora"));
        }
        if (campos.containsKey("poliza") && campos.get("poliza") != null) {
            String nuevaPoliza = (String) campos.get("poliza");
            if (!nuevaPoliza.equals(entidad.getPoliza()) && repo.existsByPoliza(nuevaPoliza)) {
                throw new IllegalArgumentException("La poliza ingresada ya se encuentra registrada en otro accidente.");
            }
            entidad.setPoliza(nuevaPoliza);
        }
        if (campos.containsKey("estado") && campos.get("estado") != null) {
            entidad.setEstado((String) campos.get("estado"));
        }
        if (campos.containsKey("fkAsignacion") && campos.get("fkAsignacion") != null) {
            Integer fkAsignacion = Integer.valueOf(campos.get("fkAsignacion").toString());
            entidad.setAsignacion(asignacionRepo.getReferenceById(fkAsignacion));
        }

        AccidenteEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }
}




