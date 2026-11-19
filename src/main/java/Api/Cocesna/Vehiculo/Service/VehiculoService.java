package Api.Cocesna.Vehiculo.Service;

import Api.Cocesna.Accidente.Repository.AccidenteRepository;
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
    private final AccidenteRepository accidenteRepo;
    private final CombustibleRepository combustibleRepo;
    private final RegistromantenimientoRepository mantenimientoRepo;
    private final DetallemantenimientoRepository detalleRepo;
    private final Api.Cocesna.Config.CloudinaryService cloudinaryService;
    private final Api.Cocesna.Area.Repository.AreaRepository areaRepo;

    public VehiculoService(VehiculoRepository repo,
                           TipoRepository tipoRepo,
                           AccidenteRepository accidenteRepo,
                           CombustibleRepository combustibleRepo,
                           RegistromantenimientoRepository mantenimientoRepo,
                           DetallemantenimientoRepository detalleRepo,
                           Api.Cocesna.Config.CloudinaryService cloudinaryService,
                           Api.Cocesna.Area.Repository.AreaRepository areaRepo) {
        this.areaRepo = areaRepo;
        this.repo = repo;
        this.tipoRepo = tipoRepo;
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
        objDTO.setRendimientoManual(entitySave.getRendimientoManual());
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
        if (entitySave.getArea() != null) {
            objDTO.setFkArea(entitySave.getArea().getIdArea());
            objDTO.setNombreArea(entitySave.getArea().getNombre());
        }
        objDTO.setColor(entitySave.getColor());
        objDTO.setNumeroMotor(entitySave.getNumeroMotor());
        objDTO.setCilindros(entitySave.getCilindros());
        objDTO.setCilindrada(entitySave.getCilindrada());
        objDTO.setTransmision(entitySave.getTransmision());
        objDTO.setTraccion(entitySave.getTraccion());
        objDTO.setCabina(entitySave.getCabina());
        objDTO.setPresionLlantas(entitySave.getPresionLlantas());
        objDTO.setMedidaLlantas(entitySave.getMedidaLlantas());
        objDTO.setFechaFicha(entitySave.getFechaFicha());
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
        objEntity.setRendimientoManual(jsonData.getRendimientoManual());
        objEntity.setNumerovin(jsonData.getNumerovin());
        objEntity.setTipocombustible(jsonData.getTipoCombustible());
        aplicarPoliza(objEntity, jsonData);
        objEntity.setEstado(jsonData.getEstado());
        objEntity.setImagen(jsonData.getImagen());
        objEntity.setImagenPublicId(jsonData.getImagenPublicId());
        if (jsonData.getFkTipo() != null) {
            objEntity.setTipo(tipoRepo.getReferenceById(jsonData.getFkTipo()));
        }
        aplicarFichaTecnica(objEntity, jsonData, false);
        return objEntity;
    }

    /**
     * Copia los datos de la ficha tecnica del DTO a la entidad. En una edicion completa (PUT) solo se pisan los datos que
     * vienen con valor, para que un cliente que no conoce la ficha (por ejemplo una version vieja de la movil) no borre lo
     * ya guardado. Para vaciar un dato se usa PATCH con el campo en null.
     */
    void aplicarFichaTecnica(VehiculoEntity e, VehiculoDTO d, boolean soloConValor) {
        if (d.getFkArea() != null) e.setArea(areaRepo.getReferenceById(d.getFkArea()));
        else if (!soloConValor) e.setArea(null);
        if (!soloConValor || d.getColor() != null) e.setColor(textoONulo(d.getColor()));
        if (!soloConValor || d.getNumeroMotor() != null) e.setNumeroMotor(textoONulo(d.getNumeroMotor()) == null ? null : textoONulo(d.getNumeroMotor()).toUpperCase());
        if (!soloConValor || d.getCilindros() != null) e.setCilindros(d.getCilindros());
        if (!soloConValor || d.getCilindrada() != null) e.setCilindrada(d.getCilindrada());
        if (!soloConValor || d.getTransmision() != null) e.setTransmision(normalizarTransmision(d.getTransmision()));
        if (!soloConValor || d.getTraccion() != null) e.setTraccion(normalizarTraccion(d.getTraccion()));
        if (!soloConValor || d.getCabina() != null) e.setCabina(textoONulo(d.getCabina()));
        if (!soloConValor || d.getPresionLlantas() != null) e.setPresionLlantas(d.getPresionLlantas());
        if (!soloConValor || d.getMedidaLlantas() != null) e.setMedidaLlantas(textoONulo(d.getMedidaLlantas()) == null ? null : textoONulo(d.getMedidaLlantas()).toUpperCase());
        if (!soloConValor || d.getFechaFicha() != null) {
            validarFechaFicha(d.getFechaFicha());
            e.setFechaFicha(d.getFechaFicha());
        }
    }

    static String textoONulo(String t) {
        if (t == null) return null;
        String s = t.trim().replaceAll("\\s+", " ");
        return s.isEmpty() ? null : s;
    }

    static String normalizarTransmision(String t) {
        String s = textoONulo(t);
        if (s == null) return null;
        return s.toLowerCase().startsWith("auto") ? "Automática" : "Manual";
    }

    static String normalizarTraccion(String t) {
        String s = textoONulo(t);
        return s == null ? null : s.toUpperCase();
    }

    static void validarFechaFicha(java.util.Date fecha) {
        if (fecha == null) return;
        java.time.LocalDate f = new java.util.Date(fecha.getTime()).toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDate();
        if (f.isAfter(java.time.LocalDate.now())) {
            throw new IllegalArgumentException("La fecha de la ficha no puede ser futura");
        }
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
        entidad.setRendimientoManual(dto.getRendimientoManual());
        entidad.setNumerovin(dto.getNumerovin());
        if (dto.getTipoCombustible() != null && !dto.getTipoCombustible().isBlank()) {
            entidad.setTipocombustible(dto.getTipoCombustible());
        }
        aplicarPoliza(entidad, dto);
        entidad.setEstado(dto.getEstado());
        if (dto.getFkTipo() != null) {
            entidad.setTipo(tipoRepo.getReferenceById(dto.getFkTipo()));
        }
        aplicarFichaTecnica(entidad, dto, true);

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

        // ---- ficha tecnica: aqui un campo en null SI vacia el dato
        if (campos.containsKey("fkArea")) {
            Object a = campos.get("fkArea");
            entidad.setArea(a == null ? null : areaRepo.getReferenceById(Integer.valueOf(a.toString())));
        }
        if (campos.containsKey("color")) entidad.setColor(textoONulo(campos.get("color") == null ? null : campos.get("color").toString()));
        if (campos.containsKey("numeroMotor")) {
            String m = textoONulo(campos.get("numeroMotor") == null ? null : campos.get("numeroMotor").toString());
            entidad.setNumeroMotor(m == null ? null : m.toUpperCase());
        }
        if (campos.containsKey("cilindros")) {
            Object c = campos.get("cilindros");
            Integer n = c == null ? null : Integer.valueOf(c.toString());
            if (n != null && (n < 1 || n > 16)) throw new IllegalArgumentException("Los cilindros deben estar entre 1 y 16");
            entidad.setCilindros(n);
        }
        if (campos.containsKey("cilindrada")) {
            Object c = campos.get("cilindrada");
            Double n = c == null ? null : Double.valueOf(c.toString());
            if (n != null && (n <= 0 || n > 99.9)) throw new IllegalArgumentException("La cilindrada debe estar entre 0.1 y 99.9 litros");
            entidad.setCilindrada(n);
        }
        if (campos.containsKey("transmision")) entidad.setTransmision(normalizarTransmision(campos.get("transmision") == null ? null : campos.get("transmision").toString()));
        if (campos.containsKey("traccion")) {
            String t = normalizarTraccion(campos.get("traccion") == null ? null : campos.get("traccion").toString());
            if (t != null && !t.equals("4X2") && !t.equals("4X4")) throw new IllegalArgumentException("La traccion debe ser 4X2 o 4X4");
            entidad.setTraccion(t);
        }
        if (campos.containsKey("cabina")) entidad.setCabina(textoONulo(campos.get("cabina") == null ? null : campos.get("cabina").toString()));
        if (campos.containsKey("presionLlantas")) {
            Object p = campos.get("presionLlantas");
            Integer n = p == null ? null : Integer.valueOf(p.toString());
            if (n != null && (n < 1 || n > 200)) throw new IllegalArgumentException("La presion de llantas debe estar entre 1 y 200 PSI");
            entidad.setPresionLlantas(n);
        }
        if (campos.containsKey("medidaLlantas")) {
            String m = textoONulo(campos.get("medidaLlantas") == null ? null : campos.get("medidaLlantas").toString());
            entidad.setMedidaLlantas(m == null ? null : m.toUpperCase());
        }

        VehiculoEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }
}
