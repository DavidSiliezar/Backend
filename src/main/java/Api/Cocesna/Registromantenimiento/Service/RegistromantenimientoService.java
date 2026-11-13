package Api.Cocesna.Registromantenimiento.Service;

import Api.Cocesna.Accidente.Repository.AccidenteRepository;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Notificacion.Service.RecordatorioConfigService;
import Api.Cocesna.Registromantenimiento.DTO.RegistromantenimientoDTO;
import Api.Cocesna.Registromantenimiento.Entity.RegistromantenimientoEntity;
import Api.Cocesna.Registromantenimiento.Repository.RegistromantenimientoRepository;
import Api.Cocesna.Taller.Repository.TallerRepository;
import Api.Cocesna.Tipomantenimiento.Repository.TipomantenimientoRepository;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;
import java.util.Map;
import Api.Cocesna.Estadomantenimiento.Repository.EstadomantenimientoRepository;
import Api.Cocesna.Prioridadmantenimiento.Repository.PrioridadmantenimientoRepository;
import java.util.stream.Collectors;

@Slf4j
@Service
@Transactional(readOnly = true)
public class RegistromantenimientoService {

    private final RegistromantenimientoRepository repo;
    private final VehiculoRepository vehiculoRepo;
    private final TallerRepository tallerRepo;
    private final TipomantenimientoRepository tipoMantenimientoRepo;
    private final AccidenteRepository accidenteRepo;
    private final EstadomantenimientoRepository estadoRepo;
    private final PrioridadmantenimientoRepository prioridadRepo;
    private final Api.Cocesna.Config.CloudinaryService cloudinaryService;
    private final Api.Cocesna.Usuario.Repository.UsuarioRepository usuarioRepo;

    public RegistromantenimientoService(RegistromantenimientoRepository repo,
                                        VehiculoRepository vehiculoRepo,
                                        TallerRepository tallerRepo,
                                        TipomantenimientoRepository tipoMantenimientoRepo,
                                        AccidenteRepository accidenteRepo,
                                        EstadomantenimientoRepository estadoRepo,
                                        PrioridadmantenimientoRepository prioridadRepo,
                                        Api.Cocesna.Config.CloudinaryService cloudinaryService,
                                        Api.Cocesna.Usuario.Repository.UsuarioRepository usuarioRepo) {
        this.repo = repo;
        this.vehiculoRepo = vehiculoRepo;
        this.tallerRepo = tallerRepo;
        this.tipoMantenimientoRepo = tipoMantenimientoRepo;
        this.accidenteRepo = accidenteRepo;
        this.estadoRepo = estadoRepo;
        this.prioridadRepo = prioridadRepo;
        this.cloudinaryService = cloudinaryService;
        this.usuarioRepo = usuarioRepo;
    }

    @Transactional
    public RegistromantenimientoDTO insertarDatos(@Valid RegistromantenimientoDTO jsonData, org.springframework.web.multipart.MultipartFile foto) throws java.io.IOException {
        return insertarDatos(jsonData, foto, null);
    }

    @Transactional
    public RegistromantenimientoDTO insertarDatos(@Valid RegistromantenimientoDTO jsonData, org.springframework.web.multipart.MultipartFile foto, String correoSesion) throws java.io.IOException {
        if (jsonData == null) {
            throw new IllegalArgumentException("El dato no puede ser nulo");
        }
        RegistromantenimientoEntity entity = convertirAEntity(jsonData);
        entity.setResponsable(resolverResponsable(correoSesion));
        
        if (foto != null && !foto.isEmpty()) {
            java.util.Map<String, String> uploadResult = cloudinaryService.uploadImage(foto, "mantenimientos");
            entity.setImagen(uploadResult.get("url"));
            entity.setImagenPublicId(uploadResult.get("public_id"));
        }
        
        RegistromantenimientoEntity entitySave = repo.save(entity);
        return convertirADTO(entitySave);
    }

    private Api.Cocesna.Usuario.Entity.UsuarioEntity resolverResponsable(String correoSesion) {
        if (correoSesion == null || correoSesion.isBlank()) {
            return null;
        }
        return usuarioRepo.findByCorreoIgnoreCase(correoSesion).orElse(null);
    }

    public RegistromantenimientoDTO convertirADTO(RegistromantenimientoEntity entitySave) {
        if (entitySave == null) throw new Api.Cocesna.Exception.ResourceNotFoundException("Error al guardar la entidad, el resultado es nulo");
        RegistromantenimientoDTO objDTO = new RegistromantenimientoDTO();
        objDTO.setIdRegistromantenimiento(entitySave.getIdRegistromantenimiento());
        objDTO.setFechaentrada(entitySave.getFechaentrada());
        objDTO.setFechasalida(entitySave.getFechasalida());
        objDTO.setObservaciones(entitySave.getObservaciones());
        objDTO.setHoraProgramada(entitySave.getHoraProgramada());
        objDTO.setRecordatorios(entitySave.getRecordatorios());
        objDTO.setImagen(entitySave.getImagen());
        objDTO.setImagenPublicId(entitySave.getImagenPublicId());
        objDTO.setImagenReporte(entitySave.getReporteImagen());

        if (entitySave.getEstadoMantenimiento() != null) {
            objDTO.setFkEstadoMantenimiento(entitySave.getEstadoMantenimiento().getIdEstadomantenimiento());
            objDTO.setNombreEstado(entitySave.getEstadoMantenimiento().getNombreestado());
        }
        if (entitySave.getPrioridad() != null) {
            objDTO.setFkPrioridad(entitySave.getPrioridad().getIdPrioridad());
            objDTO.setNombrePrioridad(entitySave.getPrioridad().getNombreprioridad());
        }
        if (entitySave.getVehiculo() != null) {
            objDTO.setFkVehiculo(entitySave.getVehiculo().getIdVehiculo());
            objDTO.setPlacaVehiculo(entitySave.getVehiculo().getPlaca());
        }
        if (entitySave.getTaller() != null) {
            objDTO.setFkTaller(entitySave.getTaller().getIdTaller());
            objDTO.setNombreTaller(entitySave.getTaller().getNombretaller());
        }
        if (entitySave.getTipoMantenimiento() != null) {
            objDTO.setFkTipomantenimiento(entitySave.getTipoMantenimiento().getIdTipomantenimiento());
            objDTO.setNombreTipoMantenimiento(entitySave.getTipoMantenimiento().getNombretipom());
        }
        if (entitySave.getAccidente() != null) {
            objDTO.setFkAccidente(entitySave.getAccidente().getIdAccidente());
        }
        if (entitySave.getResponsable() != null) {
            objDTO.setFkResponsable(entitySave.getResponsable().getIdUsuario());
            objDTO.setNombreResponsable((entitySave.getResponsable().getNombre() + " " + entitySave.getResponsable().getApellido()).trim());
        }
        return objDTO;
    }

    public RegistromantenimientoEntity convertirAEntity(@Valid RegistromantenimientoDTO jsonData) {
        if (jsonData == null) throw new IllegalArgumentException("El dato proporcionado no puede ser nulo");
        RegistromantenimientoEntity objEntity = new RegistromantenimientoEntity();
        objEntity.setFechaentrada(jsonData.getFechaentrada());
        objEntity.setFechasalida(jsonData.getFechasalida());
        objEntity.setObservaciones(jsonData.getObservaciones());
        objEntity.setHoraProgramada(blankANull(jsonData.getHoraProgramada()));
        objEntity.setRecordatorios(RecordatorioConfigService.normalizarAvisosDeMantenimiento(jsonData.getRecordatorios()));
        objEntity.setImagen(jsonData.getImagen());
        objEntity.setImagenPublicId(jsonData.getImagenPublicId());

        if (jsonData.getFkEstadoMantenimiento() != null) {
            objEntity.setEstadoMantenimiento(estadoRepo.getReferenceById(jsonData.getFkEstadoMantenimiento()));
        } else {
            // Default to 'En Proceso' (ID=2 usually) if null, robust implementation
            estadoRepo.findByNombreestado("En Proceso").ifPresent(objEntity::setEstadoMantenimiento);
        }

        if (jsonData.getFkPrioridad() != null) {
            objEntity.setPrioridad(prioridadRepo.getReferenceById(jsonData.getFkPrioridad()));
        } else {
            // Default to 'Media'
            prioridadRepo.findByNombreprioridad("Media").ifPresent(objEntity::setPrioridad);
        }

        if (jsonData.getFkVehiculo() != null) {
            objEntity.setVehiculo(vehiculoRepo.getReferenceById(jsonData.getFkVehiculo()));
        }
        if (jsonData.getFkTaller() != null) {
            objEntity.setTaller(tallerRepo.getReferenceById(jsonData.getFkTaller()));
        }
        if (jsonData.getFkTipomantenimiento() != null) {
            objEntity.setTipoMantenimiento(tipoMantenimientoRepo.getReferenceById(jsonData.getFkTipomantenimiento()));
        }
        if (jsonData.getFkAccidente() != null) {
            objEntity.setAccidente(accidenteRepo.getReferenceById(jsonData.getFkAccidente()));
        }
        return objEntity;
    }

    public org.springframework.data.domain.Page<RegistromantenimientoDTO> listarTodos(int page, int size, String sort) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size, org.springframework.data.domain.Sort.by(sort));
        org.springframework.data.domain.Page<RegistromantenimientoEntity> entidades = repo.findAll(pageable);
        return entidades.map(this::convertirADTO);
    }

    /** Mantenimientos programados de hoy en adelante, dentro de los proximos {@code dias} dias. */
    public java.util.List<RegistromantenimientoDTO> proximos(int dias, boolean incluirVencidos) {
        int d = Math.min(Math.max(dias, 1), 365);
        java.time.LocalDate hoy = java.time.LocalDate.now(java.time.ZoneId.of("America/El_Salvador"));
        java.util.Date desde = java.util.Date.from((incluirVencidos ? hoy.minusDays(60) : hoy).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant());
        java.util.Date hasta = java.util.Date.from(hoy.plusDays(d).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant());
        return repo.findProgramadosEntre(desde, hasta).stream().map(this::convertirADTO).collect(java.util.stream.Collectors.toList());
    }

    public RegistromantenimientoDTO buscarPorId(Integer id) {
        return repo.findById(id)
                .map(this::convertirADTO)
                .orElseThrow(() -> new ResourceNotFoundException("Registro de mantenimiento no encontrado con ID: " + id));
    }

    @Transactional
    public boolean eliminarInfo(Integer id) {
        RegistromantenimientoEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Registro de mantenimiento no encontrado para eliminar con ID: " + id));
                
        try {
            if (entidad.getImagenPublicId() != null) {
                cloudinaryService.deleteImage(entidad.getImagenPublicId());
            }
        } catch (java.io.IOException e) {
            log.error("Error al eliminar imagen de Cloudinary", e);
        }
        repo.deleteById(id);
        return true;
    }

    @Transactional
    public RegistromantenimientoDTO actualizarInfo(Integer id, @Valid RegistromantenimientoDTO dto, org.springframework.web.multipart.MultipartFile foto) throws java.io.IOException {
        return actualizarInfo(id, dto, foto, null);
    }

    @Transactional
    public RegistromantenimientoDTO actualizarInfo(Integer id, @Valid RegistromantenimientoDTO dto, org.springframework.web.multipart.MultipartFile foto, String correoSesion) throws java.io.IOException {
        RegistromantenimientoEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Registro de mantenimiento no encontrado para actualizar con ID: " + id));

        validarCambioDeFecha(entidad.getFechaentrada(), dto.getFechaentrada());
        entidad.setFechaentrada(dto.getFechaentrada());
        entidad.setFechasalida(dto.getFechasalida());
        entidad.setObservaciones(dto.getObservaciones());
        // La hora y los recordatorios solo se tocan si el formulario los envía (las pantallas antiguas no los traen)
        if (dto.getHoraProgramada() != null) entidad.setHoraProgramada(blankANull(dto.getHoraProgramada()));
        if (dto.getRecordatorios() != null) {
            entidad.setRecordatorios(RecordatorioConfigService.normalizarAvisosDeMantenimiento(dto.getRecordatorios()));
        }
        if (entidad.getResponsable() == null) {
            entidad.setResponsable(resolverResponsable(correoSesion));
        }

        if (dto.getFkEstadoMantenimiento() != null) {
            validarTransicionDesdeRechazado(entidad, dto.getFkEstadoMantenimiento(), false);
            entidad.setEstadoMantenimiento(estadoRepo.getReferenceById(dto.getFkEstadoMantenimiento()));
        }
        if (dto.getFkPrioridad() != null) {
            entidad.setPrioridad(prioridadRepo.getReferenceById(dto.getFkPrioridad()));
        }
        if (dto.getFkVehiculo() != null) {
            entidad.setVehiculo(vehiculoRepo.getReferenceById(dto.getFkVehiculo()));
        }
        if (dto.getFkTaller() != null) {
            entidad.setTaller(tallerRepo.getReferenceById(dto.getFkTaller()));
        }
        if (dto.getFkTipomantenimiento() != null) {
            entidad.setTipoMantenimiento(tipoMantenimientoRepo.getReferenceById(dto.getFkTipomantenimiento()));
        }
        if (dto.getFkAccidente() != null) {
            entidad.setAccidente(accidenteRepo.getReferenceById(dto.getFkAccidente()));
        } else {
            entidad.setAccidente(null);
        }

        if (foto != null && !foto.isEmpty()) {
            if (entidad.getImagenPublicId() != null) {
                cloudinaryService.deleteImage(entidad.getImagenPublicId());
            }
            java.util.Map<String, String> uploadResult = cloudinaryService.uploadImage(foto, "mantenimientos");
            entidad.setImagen(uploadResult.get("url"));
            entidad.setImagenPublicId(uploadResult.get("public_id"));
        }

        RegistromantenimientoEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }

    @Transactional
    public RegistromantenimientoDTO actualizarParcial(Integer id, Map<String, Object> campos) {
        return actualizarParcial(id, campos, null);
    }

    @Transactional
    public RegistromantenimientoDTO actualizarParcial(Integer id, Map<String, Object> campos, String correoSesion) {
        RegistromantenimientoEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Registro de mantenimiento no encontrado para actualizar con ID: " + id));

        // Los registros anteriores a la columna FK_RESPONSABLE quedan con el usuario que los toca primero.
        if (entidad.getResponsable() == null) {
            entidad.setResponsable(resolverResponsable(correoSesion));
        }

        if (campos.containsKey("observaciones") && campos.get("observaciones") != null) {
            entidad.setObservaciones((String) campos.get("observaciones"));
        }
        if (campos.containsKey("fkEstadoMantenimiento") && campos.get("fkEstadoMantenimiento") != null) {
            Integer nuevoEstado = Integer.valueOf(campos.get("fkEstadoMantenimiento").toString());
            validarTransicionDesdeRechazado(entidad, nuevoEstado, true);
            entidad.setEstadoMantenimiento(estadoRepo.getReferenceById(nuevoEstado));
        }
        if (campos.containsKey("fkPrioridad") && campos.get("fkPrioridad") != null) {
            entidad.setPrioridad(prioridadRepo.getReferenceById(Integer.valueOf(campos.get("fkPrioridad").toString())));
        }
        if (campos.containsKey("fechasalida")) {
            Object fs = campos.get("fechasalida");
            if (fs == null) {
                entidad.setFechasalida(null);
            } else {
                try {
                    entidad.setFechasalida(new java.text.SimpleDateFormat("yyyy-MM-dd").parse(fs.toString()));
                } catch (Exception e) {
                    throw new IllegalArgumentException("Formato de fechasalida inválido. Debe ser yyyy-MM-dd");
                }
            }
        }
        if (campos.containsKey("fechaentrada")) {
            Object fe = campos.get("fechaentrada");
            if (fe == null) {
                entidad.setFechaentrada(null);
            } else {
                Date nueva;
                try {
                    nueva = new java.text.SimpleDateFormat("yyyy-MM-dd").parse(fe.toString());
                } catch (Exception e) {
                    throw new IllegalArgumentException("Formato de fechaentrada inválido. Debe ser yyyy-MM-dd");
                }
                validarCambioDeFecha(entidad.getFechaentrada(), nueva);
                entidad.setFechaentrada(nueva);
            }
        }
        if (campos.containsKey("horaProgramada")) {
            String hora = campos.get("horaProgramada") == null ? null : blankANull(campos.get("horaProgramada").toString());
            if (hora != null && !hora.matches("^([01]\\d|2[0-3]):[0-5]\\d$")) {
                throw new IllegalArgumentException("La hora debe tener el formato HH:mm");
            }
            entidad.setHoraProgramada(hora);
        }
        if (campos.containsKey("recordatorios")) {
            entidad.setRecordatorios(campos.get("recordatorios") == null ? null
                    : RecordatorioConfigService.normalizarAvisosDeMantenimiento(campos.get("recordatorios").toString()));
        }
        if (campos.containsKey("fkVehiculo") && campos.get("fkVehiculo") != null) {
            Integer fkVehiculo = Integer.valueOf(campos.get("fkVehiculo").toString());
            entidad.setVehiculo(vehiculoRepo.getReferenceById(fkVehiculo));
        }
        if (campos.containsKey("fkTaller") && campos.get("fkTaller") != null) {
            Integer fkTaller = Integer.valueOf(campos.get("fkTaller").toString());
            entidad.setTaller(tallerRepo.getReferenceById(fkTaller));
        }
        if (campos.containsKey("fkTipomantenimiento") && campos.get("fkTipomantenimiento") != null) {
            Integer fkTipom = Integer.valueOf(campos.get("fkTipomantenimiento").toString());
            entidad.setTipoMantenimiento(tipoMantenimientoRepo.getReferenceById(fkTipom));
        }
        if (campos.containsKey("fkAccidente")) {
            Object fkAcc = campos.get("fkAccidente");
            if (fkAcc != null) {
                entidad.setAccidente(accidenteRepo.getReferenceById(Integer.valueOf(fkAcc.toString())));
            } else {
                entidad.setAccidente(null);
            }
        }

        if (campos.containsKey("fkEstadoMantenimiento") && entidad.getFechasalida() != null && entidad.getFechaentrada() != null
                && entidad.getFechasalida().before(entidad.getFechaentrada())) {
            entidad.setFechaentrada(entidad.getFechasalida());
        }

        RegistromantenimientoEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }

    public Map<String, Object> contarReparacionesCompletadas(String periodo) {
        String p = (periodo != null) ? periodo.trim().toLowerCase() : "mes";
        long total;

        java.time.LocalDate hoy = java.time.LocalDate.now();
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        Date fechaInicio = null;
        Date fechaFin = null;

        if ("semana".equals(p)) {
            java.time.LocalDate lunes = hoy.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
            java.time.LocalDate domingo = hoy.with(java.time.temporal.TemporalAdjusters.nextOrSame(java.time.DayOfWeek.SUNDAY));
            fechaInicio = Date.from(lunes.atStartOfDay(zone).toInstant());
            fechaFin = Date.from(domingo.atTime(23, 59, 59).atZone(zone).toInstant());
            total = repo.countCompletadasCorrectivoEntreFechas(fechaInicio, fechaFin);
        } else if ("mes".equals(p)) {
            java.time.LocalDate inicioMes = hoy.withDayOfMonth(1);
            java.time.LocalDate finMes = hoy.with(java.time.temporal.TemporalAdjusters.lastDayOfMonth());
            fechaInicio = Date.from(inicioMes.atStartOfDay(zone).toInstant());
            fechaFin = Date.from(finMes.atTime(23, 59, 59).atZone(zone).toInstant());
            total = repo.countCompletadasCorrectivoEntreFechas(fechaInicio, fechaFin);
        } else if ("anio".equals(p) || "ano".equals(p)) {
            java.time.LocalDate inicioAnio = hoy.withDayOfYear(1);
            java.time.LocalDate finAnio = hoy.with(java.time.temporal.TemporalAdjusters.lastDayOfYear());
            fechaInicio = Date.from(inicioAnio.atStartOfDay(zone).toInstant());
            fechaFin = Date.from(finAnio.atTime(23, 59, 59).atZone(zone).toInstant());
            total = repo.countCompletadasCorrectivoEntreFechas(fechaInicio, fechaFin);
        } else {
            total = repo.countCompletadasCorrectivoTotal();
        }

        Map<String, Object> res = new java.util.HashMap<>();
        res.put("periodo", p);
        res.put("total", total);
        if (fechaInicio != null) res.put("fechaInicio", fechaInicio);
        if (fechaFin != null) res.put("fechaFin", fechaFin);
        return res;
    }

    private static final int ESTADO_COMPLETADO = 3;
    private static final int ESTADO_RECHAZADO = 4;

    private static void validarTransicionDesdeRechazado(RegistromantenimientoEntity entidad, Integer nuevoEstado, boolean cambioDeEstado) {
        Integer actual = entidad.getEstadoMantenimiento() == null ? null : entidad.getEstadoMantenimiento().getIdEstadomantenimiento();
        if (actual == null || actual != ESTADO_RECHAZADO || nuevoEstado == null) {
            return;
        }
        if (nuevoEstado == ESTADO_COMPLETADO) {
            throw new IllegalArgumentException("Un mantenimiento rechazado no se puede aprobar ni completar.");
        }
        if (nuevoEstado == ESTADO_RECHAZADO && cambioDeEstado) {
            throw new IllegalArgumentException("Este mantenimiento ya está rechazado y no se puede rechazar de nuevo.");
        }
    }

    private static void validarCambioDeFecha(Date actual, Date nueva) {
        if (nueva == null || actual == null) return;
        java.time.ZoneId zona = java.time.ZoneId.systemDefault();
        java.time.LocalDate anterior = new Date(actual.getTime()).toInstant().atZone(zona).toLocalDate();
        java.time.LocalDate elegida = new Date(nueva.getTime()).toInstant().atZone(zona).toLocalDate();
        if (!elegida.equals(anterior) && elegida.isBefore(java.time.LocalDate.now(zona))) {
            throw new IllegalArgumentException("No se puede cambiar el mantenimiento a una fecha anterior a hoy.");
        }
    }

    private static String blankANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
