package Api.Cocesna.Vehiculo.Service;

import Api.Cocesna.Accidente.Repository.AccidenteRepository;
import Api.Cocesna.Asignacionvehiculo.Repository.AsignacionvehiculoRepository;
import Api.Cocesna.Combustible.Repository.CombustibleRepository;
import Api.Cocesna.Detallemantenimiento.Repository.DetallemantenimientoRepository;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Registromantenimiento.Repository.RegistromantenimientoRepository;
import Api.Cocesna.Tipo.Repository.TipoRepository;
import Api.Cocesna.Vehiculo.EstadoPoliza;
import Api.Cocesna.Vehiculo.DTO.VehiculoDTO;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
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
public class VehiculoService {

    private final VehiculoRepository repo;
    private final TipoRepository tipoRepo;
    private final AsignacionvehiculoRepository asignacionRepo;
    private final AccidenteRepository accidenteRepo;
    private final CombustibleRepository combustibleRepo;
    private final RegistromantenimientoRepository mantenimientoRepo;
    private final DetallemantenimientoRepository detalleRepo;
    private final Api.Cocesna.Config.CloudinaryService cloudinaryService;

    public VehiculoService(VehiculoRepository repo,
                           TipoRepository tipoRepo,
                           AsignacionvehiculoRepository asignacionRepo,
                           AccidenteRepository accidenteRepo,
                           CombustibleRepository combustibleRepo,
                           RegistromantenimientoRepository mantenimientoRepo,
                           DetallemantenimientoRepository detalleRepo,
                           Api.Cocesna.Config.CloudinaryService cloudinaryService) {
        this.repo = repo;
        this.tipoRepo = tipoRepo;
        this.asignacionRepo = asignacionRepo;
        this.accidenteRepo = accidenteRepo;
        this.combustibleRepo = combustibleRepo;
        this.mantenimientoRepo = mantenimientoRepo;
        this.detalleRepo = detalleRepo;
        this.cloudinaryService = cloudinaryService;
    }

    @Transactional
    public VehiculoDTO insertarDatos(@Valid VehiculoDTO jsonData, org.springframework.web.multipart.MultipartFile foto) throws java.io.IOException {
        return insertarDatosMultiples(jsonData, foto != null ? new org.springframework.web.multipart.MultipartFile[]{foto} : null, null);
    }

    @Transactional
    public VehiculoDTO insertarDatosMultiples(@Valid VehiculoDTO jsonData,
                                              org.springframework.web.multipart.MultipartFile[] foto,
                                              org.springframework.web.multipart.MultipartFile[] fotos) throws java.io.IOException {
        if (jsonData == null) {
            throw new IllegalArgumentException("El dato no puede ser nulo");
        }
        if (jsonData.getTipoCombustible() == null || jsonData.getTipoCombustible().isBlank()) {
            throw new IllegalArgumentException("El tipo de combustible del vehículo es obligatorio");
        }
        VehiculoEntity entity = convertirAEntity(jsonData);

        java.util.List<org.springframework.web.multipart.MultipartFile> listaArchivos = new java.util.ArrayList<>();
        if (foto != null && foto.length > 0) {
            for (org.springframework.web.multipart.MultipartFile f : foto) {
                if (f != null && !f.isEmpty()) listaArchivos.add(f);
            }
        } else if (fotos != null && fotos.length > 0) {
            for (org.springframework.web.multipart.MultipartFile f : fotos) {
                if (f != null && !f.isEmpty()) listaArchivos.add(f);
            }
        }

        java.util.List<String> urls = new java.util.ArrayList<>();
        java.util.List<String> publicIds = new java.util.ArrayList<>();

        if (jsonData.getImagen() != null && !jsonData.getImagen().isBlank()) {
            for (String u : jsonData.getImagen().split(",")) {
                String trimmed = u.trim();
                if (!trimmed.isEmpty()) urls.add(trimmed);
            }
        }

        for (org.springframework.web.multipart.MultipartFile file : listaArchivos) {
            java.util.Map<String, String> uploadResult = cloudinaryService.uploadImage(file, "vehiculos");
            if (uploadResult != null && uploadResult.containsKey("url")) {
                urls.add(uploadResult.get("url"));
                publicIds.add(uploadResult.get("public_id"));
            }
        }

        if (!urls.isEmpty()) {
            entity.setImagen(String.join(",", urls));
        }
        if (!publicIds.isEmpty()) {
            entity.setImagenPublicId(String.join(",", publicIds));
        }

        VehiculoEntity entitySave = repo.save(entity);
        return convertirADTO(entitySave);
    }

    public VehiculoDTO convertirADTO(VehiculoEntity entitySave) {
        if (entitySave == null) throw new Api.Cocesna.Exception.ResourceNotFoundException("Error al guardar la entidad, el resultado es nulo");
        VehiculoDTO objDTO = new VehiculoDTO();
        objDTO.setIdVehiculo(entitySave.getIdVehiculo());
        objDTO.setPlaca(entitySave.getPlaca());
        objDTO.setAnio(entitySave.getAnio());
        objDTO.setKilometraje(entitySave.getKilometraje());
        objDTO.setNumerovin(entitySave.getNumerovin());
        objDTO.setTipoCombustible(entitySave.getTipocombustible());
        objDTO.setAseguradora(entitySave.getAseguradora());
        objDTO.setPoliza(entitySave.getPoliza());
        objDTO.setVencimientoPoliza(entitySave.getVencimientoPoliza());
        java.time.LocalDate hoy = EstadoPoliza.hoy();
        objDTO.setEstadoPoliza(EstadoPoliza.calcular(entitySave.getPoliza(), entitySave.getVencimientoPoliza(), hoy));
        objDTO.setDiasVencimientoPoliza(EstadoPoliza.diasParaVencer(entitySave.getVencimientoPoliza(), hoy));
        objDTO.setEstado(entitySave.getEstado());
        objDTO.setImagen(entitySave.getImagen());
        objDTO.setImagenPublicId(entitySave.getImagenPublicId());
        if (entitySave.getTipo() != null) {
            objDTO.setFkTipo(entitySave.getTipo().getIdTipo());
            objDTO.setNombreTipo(entitySave.getTipo().getNombretipo());
            if (entitySave.getTipo().getModelo() != null) {
                objDTO.setNombreModelo(entitySave.getTipo().getModelo().getNombremodelo());
                if (entitySave.getTipo().getModelo().getMarca() != null) {
                    objDTO.setNombreMarca(entitySave.getTipo().getModelo().getMarca().getNombremarca());
                }
            }
        }
        return objDTO;
    }

    public VehiculoEntity convertirAEntity(@Valid VehiculoDTO jsonData) {
        if (jsonData == null) throw new IllegalArgumentException("El dato proporcionado no puede ser nulo");
        VehiculoEntity objEntity = new VehiculoEntity();
        objEntity.setPlaca(normalizarPlaca(jsonData.getPlaca()));
        objEntity.setAnio(jsonData.getAnio());
        objEntity.setKilometraje(jsonData.getKilometraje());
        objEntity.setNumerovin(jsonData.getNumerovin());
        objEntity.setTipocombustible(jsonData.getTipoCombustible());
        aplicarPoliza(objEntity, jsonData);
        objEntity.setEstado(jsonData.getEstado());
        objEntity.setImagen(jsonData.getImagen());
        objEntity.setImagenPublicId(jsonData.getImagenPublicId());
        if (jsonData.getFkTipo() != null) {
            objEntity.setTipo(tipoRepo.getReferenceById(jsonData.getFkTipo()));
        }
        return objEntity;
    }

    private static void validarVencimientoPoliza(java.util.Date actual, java.util.Date nueva) {
        if (nueva == null) return;
        java.time.ZoneId zona = java.time.ZoneId.systemDefault();
        java.time.LocalDate elegida = new java.util.Date(nueva.getTime()).toInstant().atZone(zona).toLocalDate();
        if (actual != null && elegida.equals(new java.util.Date(actual.getTime()).toInstant().atZone(zona).toLocalDate())) {
            return;
        }
        if (elegida.isBefore(java.time.LocalDate.now(zona))) {
            throw new IllegalArgumentException("La fecha de vencimiento de la póliza no puede ser anterior a hoy.");
        }
    }

    /** Unica aseguradora de la flota. */
    public static final String ASEGURADORA_UNICA = "ACSA";

    private static final java.util.regex.Pattern PLACA = java.util.regex.Pattern.compile("^MI-[0-9]{3,6}$");

    /** Matricula en mayuscula y sin espacios sobrantes (ej. "mi-1079 " -> "MI-1079"). */
    static String normalizarPlaca(String placa) {
        return placa == null ? null : placa.trim().toUpperCase();
    }

    static String validarPlaca(String placa) {
        String p = normalizarPlaca(placa);
        if (p == null || !PLACA.matcher(p).matches()) {
            throw new IllegalArgumentException("La matrícula debe tener el formato MI-1234");
        }
        return p;
    }

    private static void aplicarPoliza(VehiculoEntity entidad, VehiculoDTO dto) {
        // Solo hay una aseguradora (ACSA): ya no se elige.
        entidad.setAseguradora(ASEGURADORA_UNICA);
        if (dto.getPoliza() == null) return;
        String poliza = dto.getPoliza().trim();
        if (!poliza.isEmpty() && dto.getVencimientoPoliza() == null) {
            throw new IllegalArgumentException("Indique la fecha de vencimiento de la póliza");
        }
        if (!poliza.isEmpty()) {
            validarVencimientoPoliza(entidad.getVencimientoPoliza(), dto.getVencimientoPoliza());
        }
        entidad.setPoliza(poliza.isEmpty() ? null : poliza.toUpperCase());
        entidad.setVencimientoPoliza(poliza.isEmpty() ? null : dto.getVencimientoPoliza());
    }

    public org.springframework.data.domain.Page<VehiculoDTO> listarTodos(int page, int size, String sort) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size, org.springframework.data.domain.Sort.by(sort));
        org.springframework.data.domain.Page<VehiculoEntity> entidades = repo.findAll(pageable);
        return entidades.map(this::convertirADTO);
    }

    public VehiculoDTO buscarPorId(Integer id) {
        return repo.findById(id)
                .map(this::convertirADTO)
                .orElseThrow(() -> new ResourceNotFoundException("Vehículo no encontrado con ID: " + id));
    }

    public VehiculoDTO buscarPorPlaca(String placa) {
        return repo.findByPlaca(placa)
                .map(this::convertirADTO)
                .orElseThrow(() -> new ResourceNotFoundException("Vehículo no encontrado con placa: " + placa));
    }

    @Transactional
    public boolean eliminarInfo(Integer id) {
        VehiculoEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehículo no encontrado para eliminar con ID: " + id));
                
        try {
            if (entidad.getImagenPublicId() != null) {
                for (String pid : entidad.getImagenPublicId().split(",")) {
                    String trimmed = pid.trim();
                    if (!trimmed.isEmpty()) {
                        cloudinaryService.deleteImage(trimmed);
                    }
                }
            }
        } catch (java.io.IOException e) {
            log.error("Error al eliminar imagen de Cloudinary", e);
        }

        detalleRepo.deleteByVehiculoId(id);
        mantenimientoRepo.deleteByVehiculoId(id);
        combustibleRepo.deleteByVehiculoId(id);
        accidenteRepo.deleteByVehiculoId(id);
        asignacionRepo.deleteByVehiculoId(id);
        repo.deleteById(id);
        return true;
    }

    @Transactional
    public VehiculoDTO actualizarInfo(Integer id, @Valid VehiculoDTO dto, org.springframework.web.multipart.MultipartFile foto) throws java.io.IOException {
        return actualizarInfoMultiples(id, dto, foto != null ? new org.springframework.web.multipart.MultipartFile[]{foto} : null, null);
    }

    @Transactional
    public VehiculoDTO actualizarInfoMultiples(Integer id, @Valid VehiculoDTO dto,
                                               org.springframework.web.multipart.MultipartFile[] foto,
                                               org.springframework.web.multipart.MultipartFile[] fotos) throws java.io.IOException {
        VehiculoEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehículo no encontrado para actualizar con ID: " + id));

        entidad.setPlaca(normalizarPlaca(dto.getPlaca()));
        entidad.setAnio(dto.getAnio());
        entidad.setKilometraje(dto.getKilometraje());
        entidad.setNumerovin(dto.getNumerovin());
        if (dto.getTipoCombustible() != null && !dto.getTipoCombustible().isBlank()) {
            entidad.setTipocombustible(dto.getTipoCombustible());
        }
        aplicarPoliza(entidad, dto);
        entidad.setEstado(dto.getEstado());
        if (dto.getFkTipo() != null) {
            entidad.setTipo(tipoRepo.getReferenceById(dto.getFkTipo()));
        }

        java.util.List<org.springframework.web.multipart.MultipartFile> listaArchivos = new java.util.ArrayList<>();
        if (foto != null && foto.length > 0) {
            for (org.springframework.web.multipart.MultipartFile f : foto) {
                if (f != null && !f.isEmpty()) listaArchivos.add(f);
            }
        } else if (fotos != null && fotos.length > 0) {
            for (org.springframework.web.multipart.MultipartFile f : fotos) {
                if (f != null && !f.isEmpty()) listaArchivos.add(f);
            }
        }

        java.util.List<String> urlsFinales = new java.util.ArrayList<>();
        java.util.List<String> publicIdsFinales = new java.util.ArrayList<>();

        if (dto.getImagen() != null && !dto.getImagen().isBlank()) {
            for (String u : dto.getImagen().split(",")) {
                String trimmed = u.trim();
                if (!trimmed.isEmpty()) urlsFinales.add(trimmed);
            }
        } else if (listaArchivos.isEmpty() && entidad.getImagen() != null) {
            urlsFinales.add(entidad.getImagen());
        }

        for (org.springframework.web.multipart.MultipartFile file : listaArchivos) {
            java.util.Map<String, String> uploadResult = cloudinaryService.uploadImage(file, "vehiculos");
            if (uploadResult != null && uploadResult.containsKey("url")) {
                urlsFinales.add(uploadResult.get("url"));
                publicIdsFinales.add(uploadResult.get("public_id"));
            }
        }

        if (entidad.getImagenPublicId() != null && !entidad.getImagenPublicId().isBlank()) {
            for (String pid : entidad.getImagenPublicId().split(",")) {
                String trimmed = pid.trim();
                if (!trimmed.isEmpty() && !publicIdsFinales.contains(trimmed)) {
                    publicIdsFinales.add(trimmed);
                }
            }
        }

        entidad.setImagen(urlsFinales.isEmpty() ? null : String.join(",", urlsFinales));
        entidad.setImagenPublicId(publicIdsFinales.isEmpty() ? null : String.join(",", publicIdsFinales));

        VehiculoEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }

    @Transactional
    public VehiculoDTO actualizarParcial(Integer id, Map<String, Object> campos) {
        VehiculoEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehículo no encontrado para actualizar con ID: " + id));

        if (campos.containsKey("placa") && campos.get("placa") != null) {
            entidad.setPlaca(validarPlaca((String) campos.get("placa")));
        }
        if (campos.containsKey("anio") && campos.get("anio") != null) {
            entidad.setAnio(Integer.valueOf(campos.get("anio").toString()));
        }
        if (campos.containsKey("kilometraje") && campos.get("kilometraje") != null) {
            entidad.setKilometraje(Double.valueOf(campos.get("kilometraje").toString()));
        }
        if (campos.containsKey("numerovin") && campos.get("numerovin") != null) {
            entidad.setNumerovin((String) campos.get("numerovin"));
        }

        if (campos.containsKey("tipoCombustible") && campos.get("tipoCombustible") != null) {
            String tipoCombustible = campos.get("tipoCombustible").toString();
            if (!"Diésel".equals(tipoCombustible) && !"Gasolina".equals(tipoCombustible)) {
                throw new IllegalArgumentException("El tipo de combustible del vehículo debe ser Diésel o Gasolina");
            }
            entidad.setTipocombustible(tipoCombustible);
        }
        if (campos.containsKey("estado") && campos.get("estado") != null) {
            entidad.setEstado((String) campos.get("estado"));
        }
        if (campos.containsKey("fkTipo") && campos.get("fkTipo") != null) {
            Integer fkTipo = Integer.valueOf(campos.get("fkTipo").toString());
            entidad.setTipo(tipoRepo.getReferenceById(fkTipo));
        }

        VehiculoEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }
}
