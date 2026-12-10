package Api.Cocesna.Uso.Service;

import Api.Cocesna.Config.CloudinaryService;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Sitio.Entity.SitioEntity;
import Api.Cocesna.Sitio.Repository.SitioRepository;
import Api.Cocesna.Usuario.TipoPersonal;
import Api.Cocesna.Uso.DTO.*;
import Api.Cocesna.Uso.Entity.UsoConductorEntity;
import Api.Cocesna.Uso.Entity.UsoVehiculoEntity;
import Api.Cocesna.Uso.Repository.UsoVehiculoRepository;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Bitacora unificada de uso de vehiculo (reemplaza "Control de uso" y "Control de salida / kilometraje" en papel).
 * Salida: el tecnico elige sitio y vehiculo, llena los datos y firma. Llegada: registra km, combustible y firmas y cierra.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
public class UsoVehiculoService {

    static final List<String> NIVELES = List.of("E", "1/4", "1/2", "3/4", "F");
    static final int MAX_FIRMA_BYTES = 600 * 1024;
    private static final String CARPETA_FIRMAS = "cocesna/firmas";

    private final UsoVehiculoRepository repo;
    private final VehiculoRepository vehiculoRepo;
    private final SitioRepository sitioRepo;
    private final UsuarioRepository usuarioRepo;
    private final CloudinaryService cloudinary;

    public UsoVehiculoService(UsoVehiculoRepository repo, VehiculoRepository vehiculoRepo, SitioRepository sitioRepo,
                              UsuarioRepository usuarioRepo, CloudinaryService cloudinary) {
        this.repo = repo;
        this.vehiculoRepo = vehiculoRepo;
        this.sitioRepo = sitioRepo;
        this.usuarioRepo = usuarioRepo;
        this.cloudinary = cloudinary;
    }

    // ------------------------------------------------------------------ consultas

    /** Vehiculos que se pueden elegir: sin uso abierto y que no esten en mantenimiento. */
    public List<VehiculoDisponibleDTO> disponibles() {
        Set<Integer> enUso = repo.findByEstado(UsoVehiculoEntity.EN_USO).stream()
                .map(u -> u.getVehiculo().getIdVehiculo()).collect(Collectors.toSet());
        return vehiculoRepo.findAll().stream()
                .filter(v -> !enUso.contains(v.getIdVehiculo()))
                .filter(v -> !"Mantenimiento".equalsIgnoreCase(v.getEstado()))
                .sorted(Comparator.comparing(VehiculoEntity::getPlaca))
                .map(v -> {
                    VehiculoDisponibleDTO d = new VehiculoDisponibleDTO();
                    d.setIdVehiculo(v.getIdVehiculo());
                    d.setPlaca(v.getPlaca());
                    d.setKilometraje(v.getKilometraje());
                    d.setEstado(v.getEstado());
                    return d;
                })
                .collect(Collectors.toList());
    }

    /** Usuarios activos que pueden acompanar en una salida (no tienen ya un vehiculo en uso). */
    public List<UsoConductorDTO> conductoresDisponibles() {
        Set<Integer> ocupados = repo.findByEstado(UsoVehiculoEntity.EN_USO).stream()
                .flatMap(u -> u.getConductores().stream())
                .map(c -> c.getUsuario().getIdUsuario())
                .collect(Collectors.toSet());
        return usuarioRepo.findAll().stream()
                .filter(u -> u.getActivo() == null || u.getActivo() == 1)
                .filter(u -> !ocupados.contains(u.getIdUsuario()))
                .sorted(Comparator.comparing(u -> nombre(u).toLowerCase()))
                .map(u -> {
                    UsoConductorDTO d = new UsoConductorDTO();
                    d.setIdUsuario(u.getIdUsuario());
                    d.setNombre(nombre(u));
                    return d;
                })
                .collect(Collectors.toList());
    }

    /** Usos abiertos: quien tiene cada vehiculo en este momento (lista de vehiculos y GPS). */
    public List<UsoDTO> activos() {
        return repo.findByEstado(UsoVehiculoEntity.EN_USO).stream().map(this::aDTO).collect(Collectors.toList());
    }

    /** Uso abierto del usuario autenticado (su ficha de vehiculo en la movil), o null si no tiene destino activo. */
    public UsoDTO activoDeUsuario(String correo) {
        UsuarioEntity u = usuario(correo);
        return repo.findFirstByConductores_Usuario_IdUsuarioAndEstado(u.getIdUsuario(), UsoVehiculoEntity.EN_USO)
                .map(this::aDTO).orElse(null);
    }

    /** Historial propio (destinos recientes) del usuario autenticado. */
    public List<UsoDTO> misUsos(String correo, int limite) {
        UsuarioEntity u = usuario(correo);
        int tope = Math.max(1, Math.min(limite, 100));
        return repo.findDistinctByConductores_Usuario_IdUsuarioOrderByFechaSalidaDesc(u.getIdUsuario()).stream()
                .limit(tope).map(this::aDTO).collect(Collectors.toList());
    }

    public UsoDTO obtener(Integer id) {
        return aDTO(repo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Uso no encontrado con ID: " + id)));
    }

    /** Historial filtrable (para reportes y el Excel). Cualquier filtro puede ir null. */
    public List<UsoDTO> historial(Integer idVehiculo, Integer idSitio, Date desde, Date hasta) {
        return repo.findAllByOrderByFechaSalidaDesc().stream()
                .filter(u -> idVehiculo == null || u.getVehiculo().getIdVehiculo().equals(idVehiculo))
                .filter(u -> idSitio == null || u.getSitio().getIdSitio().equals(idSitio))
                .filter(u -> desde == null || !u.getFechaSalida().before(desde))
                .filter(u -> hasta == null || !u.getFechaSalida().after(hasta))
                .map(this::aDTO)
                .collect(Collectors.toList());
    }

    // ------------------------------------------------------------------ salida

    @Transactional
    public UsoDTO registrarSalida(UsoSalidaDTO dto, String correo) {
        UsuarioEntity registra = usuario(correo);
        String nivel = nivelValido(dto.getNivelCombustible());

        VehiculoEntity vehiculo = vehiculoRepo.findById(dto.getIdVehiculo())
                .orElseThrow(() -> new ResourceNotFoundException("Vehículo no encontrado con ID: " + dto.getIdVehiculo()));
        if ("Mantenimiento".equalsIgnoreCase(vehiculo.getEstado())) {
            throw new IllegalArgumentException("El vehículo " + vehiculo.getPlaca() + " está en mantenimiento y no se puede usar.");
        }
        if (repo.existsByVehiculo_IdVehiculoAndEstado(vehiculo.getIdVehiculo(), UsoVehiculoEntity.EN_USO)) {
            throw new IllegalArgumentException("El vehículo " + vehiculo.getPlaca() + " ya está en uso.");
        }
        if (vehiculo.getKilometraje() != null && dto.getKmSalida() < vehiculo.getKilometraje()) {
            throw new IllegalArgumentException("El kilometraje de salida no puede ser menor al último registrado ("
                    + vehiculo.getKilometraje().intValue() + " km).");
        }

        boolean otroDestino = Boolean.TRUE.equals(dto.getOtroDestino());
        SitioEntity sitio;
        if (otroDestino) {
            // Destino fuera de los sitios (ej. "Frontera"): el sitio lo decide el tipo de personal del conductor principal.
            if (limpiar(dto.getDestinoMision()) == null) {
                throw new IllegalArgumentException("Escribe a dónde vas (por ejemplo: Frontera).");
            }
            sitio = sitioParaOtroDestino(registra);
        } else {
            if (dto.getIdSitio() == null) throw new IllegalArgumentException("Debes elegir un destino");
            sitio = sitioRepo.findById(dto.getIdSitio())
                    .orElseThrow(() -> new ResourceNotFoundException("Sitio no encontrado con ID: " + dto.getIdSitio()));
        }
        if (sitio.getActivo() == null || sitio.getActivo() == 0) {
            throw new IllegalArgumentException("El sitio \"" + sitio.getNombre() + "\" no está disponible.");
        }

        UsoVehiculoEntity uso = new UsoVehiculoEntity();
        uso.setVehiculo(vehiculo);
        uso.setSitio(sitio);
        uso.setDestinoMision(limpiar(dto.getDestinoMision()));
        uso.setKmSalida(dto.getKmSalida());
        uso.setFechaSalida(new Date());
        uso.setNivelCombustibleSalida(nivel);
        uso.setObservacionesSalida(limpiar(dto.getObservaciones()));
        uso.setFirmaAutorizacionUrl(subirFirma(dto.getFirmaAutorizacionBase64()));
        uso.setEstado(UsoVehiculoEntity.EN_USO);
        uso.setUsuarioRegistro(registra);

        // Conductores: el que registra es siempre el principal; los demas son acompanantes.
        List<UsoConductorDTO> pedidos = dto.getConductores() == null ? new ArrayList<>() : new ArrayList<>(dto.getConductores());
        UsoConductorDTO principal = pedidos.stream()
                .filter(c -> registra.getIdUsuario().equals(c.getIdUsuario())).findFirst().orElse(null);
        if (principal == null) {
            throw new IllegalArgumentException("Debes incluirte como conductor con tus iniciales y tu firma.");
        }
        pedidos.remove(principal);
        pedidos.add(0, principal);

        Set<Integer> vistos = new HashSet<>();
        for (UsoConductorDTO c : pedidos) {
            if (c.getIdUsuario() == null || !vistos.add(c.getIdUsuario())) {
                throw new IllegalArgumentException("Hay un conductor repetido o sin usuario.");
            }
            String iniciales = limpiar(c.getIniciales());
            if (iniciales == null || iniciales.isBlank()) {
                throw new IllegalArgumentException("Cada conductor debe llevar sus iniciales.");
            }
            if (iniciales.length() > 60) throw new IllegalArgumentException("Las iniciales no pueden superar 60 caracteres.");
            boolean esPrincipal = c == principal;
            if (esPrincipal && (c.getFirmaBase64() == null || c.getFirmaBase64().isBlank())) {
                throw new IllegalArgumentException("Falta tu firma para registrar la salida.");
            }
            UsuarioEntity usuario = esPrincipal ? registra : usuarioPorId(c.getIdUsuario());
            if (repo.findFirstByConductores_Usuario_IdUsuarioAndEstado(usuario.getIdUsuario(), UsoVehiculoEntity.EN_USO).isPresent()) {
                throw new IllegalArgumentException(nombre(usuario) + " ya tiene un vehículo en uso. Debe cerrar su uso primero.");
            }
            UsoConductorEntity uc = new UsoConductorEntity();
            uc.setUso(uso);
            uc.setUsuario(usuario);
            uc.setIniciales(iniciales);
            uc.setFirmaSalidaUrl(subirFirma(c.getFirmaBase64()));
            uc.setEsPrincipal(esPrincipal ? 1 : 0);
            uso.getConductores().add(uc);
        }

        if ("Operativo".equalsIgnoreCase(vehiculo.getEstado())) {
            vehiculo.setEstado("En uso");
            vehiculoRepo.save(vehiculo);
        }
        try {
            UsoVehiculoEntity guardado = repo.saveAndFlush(uso);
            log.info("Salida registrada: uso {} vehiculo {} por {}", guardado.getIdUso(), vehiculo.getPlaca(), correo);
            return aDTO(guardado);
        } catch (DataIntegrityViolationException e) {
            // Dos personas eligieron el mismo vehiculo a la vez: el indice unico de la base lo impide.
            throw new IllegalArgumentException("El vehículo " + vehiculo.getPlaca() + " acaba de ser tomado por otra persona.");
        }
    }

    /** Hoja de reporte (y nombres de respaldo) de los sitios que reciben los destinos fuera de los sitios. */
    static final String HOJA_OFICINA = "OF_UNIDAD", HOJA_AREA_TECNICA = "AREA TECNICA";

    /**
     * Sitio de un viaje a un destino fuera de los sitios: Oficina si el conductor principal es administrativo, Area Tecnica
     * si es tecnico. Si el trabajador no tiene tipo, no se adivina: se pide que se lo asignen (decide a que centro de costo
     * se carga el combustible). Los sitios se buscan por su hoja de reporte y, si no, por nombre; nunca por posicion.
     */
    SitioEntity sitioParaOtroDestino(UsuarioEntity conductor) {
        String tipo = conductor.getTipoPersonal();
        if (!TipoPersonal.ADMINISTRATIVO.equals(tipo) && !TipoPersonal.TECNICO.equals(tipo)) {
            throw new IllegalArgumentException("Tu perfil no tiene el tipo de personal (Administrativo o Técnico). "
                    + "Pide a un administrador que lo asigne en Trabajadores antes de salir a un destino fuera de los sitios.");
        }
        boolean admin = TipoPersonal.ADMINISTRATIVO.equals(tipo);
        String hoja = admin ? HOJA_OFICINA : HOJA_AREA_TECNICA;
        String[] nombres = admin ? new String[]{"Oficina"} : new String[]{"Área Técnica", "Area Tecnica"};
        java.util.Optional<SitioEntity> encontrado = sitioRepo.findFirstByHojaReporteIgnoreCaseOrderByIdSitioAsc(hoja);
        for (int i = 0; i < nombres.length && (encontrado == null || encontrado.isEmpty()); i++) {
            encontrado = sitioRepo.findFirstByNombreIgnoreCaseOrderByIdSitioAsc(nombres[i]);
        }
        if (encontrado == null || encontrado.isEmpty()) {
            throw new IllegalStateException("No existe el sitio \"" + (admin ? "Oficina" : "Área Técnica")
                    + "\" en el sistema. Avisa al administrador para que lo cree antes de registrar salidas a otros destinos.");
        }
        return encontrado.get();
    }

    // ------------------------------------------------------------------ sitio (correccion desde el cuadre)

    /**
     * Cambia el sitio de un viaje (por ejemplo, un destino fuera de los sitios que va a Oficina si fue administrativo o a
     * Area Tecnica si fue tecnico). Solo cambia el centro de costo al que se carga el viaje; los km y fechas no se tocan.
     */
    @Transactional
    public UsoDTO cambiarSitio(Integer id, Integer idSitio) {
        if (idSitio == null) throw new IllegalArgumentException("Elige el sitio.");
        UsoVehiculoEntity uso = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Viaje no encontrado con ID: " + id));
        uso.setSitio(sitioRepo.findById(idSitio)
                .orElseThrow(() -> new ResourceNotFoundException("Sitio no encontrado con ID: " + idSitio)));
        return aDTO(repo.save(uso));
    }

    // ------------------------------------------------------------------ llegada

    @Transactional
    public UsoDTO cerrar(Integer id, UsoCierreDTO dto, String correo, boolean esAdmin) {
        UsuarioEntity cierra = usuario(correo);
        UsoVehiculoEntity uso = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Uso no encontrado con ID: " + id));
        if (!UsoVehiculoEntity.EN_USO.equals(uso.getEstado())) {
            throw new IllegalArgumentException("Este uso ya fue cerrado.");
        }
        boolean esConductor = uso.getConductores().stream()
                .anyMatch(c -> c.getUsuario().getIdUsuario().equals(cierra.getIdUsuario()));
        if (!esConductor && !esAdmin) {
            throw new IllegalArgumentException("Solo un conductor de este uso o un administrador puede cerrarlo.");
        }
        if (dto.getKmLlegada() < uso.getKmSalida()) {
            throw new IllegalArgumentException("El kilometraje de llegada no puede ser menor al de salida ("
                    + uso.getKmSalida() + " km).");
        }
        String nivel = nivelValido(dto.getNivelCombustible());

        Map<Integer, String> firmas = new HashMap<>();
        if (dto.getFirmas() != null) {
            for (UsoConductorDTO f : dto.getFirmas()) {
                if (f.getIdUsuario() != null && f.getFirmaBase64() != null && !f.getFirmaBase64().isBlank()) {
                    firmas.put(f.getIdUsuario(), f.getFirmaBase64());
                }
            }
        }
        // El conductor que cierra debe firmar; si cierra un admin por el tecnico, no se exige firma.
        if (esConductor && !firmas.containsKey(cierra.getIdUsuario())) {
            throw new IllegalArgumentException("Falta tu firma para registrar la llegada.");
        }
        for (UsoConductorDTO f : dto.getFirmas() == null ? List.<UsoConductorDTO>of() : dto.getFirmas()) {
            if (uso.getConductores().stream().noneMatch(c -> c.getUsuario().getIdUsuario().equals(f.getIdUsuario()))) {
                throw new IllegalArgumentException("Hay una firma de alguien que no es conductor de este uso.");
            }
        }

        for (UsoConductorEntity c : uso.getConductores()) {
            String b64 = firmas.get(c.getUsuario().getIdUsuario());
            if (b64 != null) c.setFirmaLlegadaUrl(subirFirma(b64));
        }
        uso.setKmLlegada(dto.getKmLlegada());
        uso.setFechaLlegada(new Date());
        uso.setNivelCombustibleLlegada(nivel);
        uso.setObservacionesLlegada(limpiar(dto.getObservaciones()));
        uso.setEstado(UsoVehiculoEntity.CERRADO);
        if (!esConductor) uso.setUsuarioCierre(cierra);

        VehiculoEntity vehiculo = uso.getVehiculo();
        if (vehiculo.getKilometraje() == null || dto.getKmLlegada() > vehiculo.getKilometraje()) {
            vehiculo.setKilometraje(dto.getKmLlegada().doubleValue());
        }
        if ("En uso".equalsIgnoreCase(vehiculo.getEstado())) vehiculo.setEstado("Operativo");
        vehiculoRepo.save(vehiculo);

        UsoVehiculoEntity guardado = repo.save(uso);
        log.info("Uso {} cerrado por {} (admin={})", id, correo, esAdmin);
        return aDTO(guardado);
    }

    // ------------------------------------------------------------------ utilidades

    private UsuarioEntity usuario(String correo) {
        return usuarioRepo.findByCorreo(correo)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
    }

    private UsuarioEntity usuarioPorId(Integer id) {
        return usuarioRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + id));
    }

    private String nivelValido(String nivel) {
        String n = nivel == null ? "" : nivel.trim().toUpperCase();
        switch (n) {
            case "E": return "0";
            case "1/4": return "25";
            case "1/2": return "50";
            case "3/4": return "75";
            case "F": return "100";
            default: break;
        }
        try {
            int p = Integer.parseInt(n);
            if (p >= 0 && p <= 100) return String.valueOf(p);
        } catch (NumberFormatException ignorada) { /* cae al error */ }
        throw new IllegalArgumentException("El nivel de combustible debe ser un porcentaje entre 0 y 100.");
    }

    private String limpiar(String texto) {
        if (texto == null) return null;
        String t = texto.trim().replaceAll("\\s+", " ");
        return t.isEmpty() ? null : t;
    }

    private String nombre(UsuarioEntity u) {
        return (u.getNombre() + " " + u.getApellido()).trim();
    }

    /** Sube una firma (PNG en base64) a Cloudinary y devuelve su URL; null si no hay firma. */
    private String subirFirma(String base64) {
        if (base64 == null || base64.isBlank()) return null;
        String limpio = base64.contains(",") ? base64.substring(base64.indexOf(',') + 1) : base64;
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(limpio.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("La firma no tiene un formato válido.");
        }
        if (bytes.length == 0 || bytes.length > MAX_FIRMA_BYTES) {
            throw new IllegalArgumentException("La firma está vacía o es demasiado grande.");
        }
        try {
            return cloudinary.uploadBytes(bytes, CARPETA_FIRMAS);
        } catch (IOException e) {
            log.error("No se pudo subir la firma", e);
            throw new Api.Cocesna.Exception.NegocioException("No se pudo guardar la firma. Intenta de nuevo.", e);
        }
    }

    UsoDTO aDTO(UsoVehiculoEntity u) {
        UsoDTO d = new UsoDTO();
        d.setIdUso(u.getIdUso());
        d.setIdVehiculo(u.getVehiculo().getIdVehiculo());
        d.setPlaca(u.getVehiculo().getPlaca());
        d.setIdSitio(u.getSitio().getIdSitio());
        d.setSitio(u.getSitio().getNombre());
        d.setDestinoMision(u.getDestinoMision());
        d.setKmSalida(u.getKmSalida());
        d.setFechaSalida(u.getFechaSalida());
        d.setNivelCombustibleSalida(u.getNivelCombustibleSalida());
        d.setObservacionesSalida(u.getObservacionesSalida());
        d.setFirmaAutorizacionUrl(u.getFirmaAutorizacionUrl());
        d.setKmLlegada(u.getKmLlegada());
        d.setFechaLlegada(u.getFechaLlegada());
        d.setNivelCombustibleLlegada(u.getNivelCombustibleLlegada());
        d.setObservacionesLlegada(u.getObservacionesLlegada());
        if (u.getKmLlegada() != null) d.setKmRecorridos(u.getKmLlegada() - u.getKmSalida());
        d.setEstado(u.getEstado());
        d.setIdUsuarioRegistro(u.getUsuarioRegistro().getIdUsuario());
        d.setUsuarioRegistro(nombre(u.getUsuarioRegistro()));
        if (u.getUsuarioCierre() != null) d.setUsuarioCierre(nombre(u.getUsuarioCierre()));
        d.setConductores(u.getConductores().stream().map(c -> {
            UsoConductorDTO cd = new UsoConductorDTO();
            cd.setIdUsuario(c.getUsuario().getIdUsuario());
            cd.setNombre(nombre(c.getUsuario()));
            cd.setIniciales(c.getIniciales());
            cd.setFirmaSalidaUrl(c.getFirmaSalidaUrl());
            cd.setFirmaLlegadaUrl(c.getFirmaLlegadaUrl());
            cd.setEsPrincipal(c.getEsPrincipal() != null && c.getEsPrincipal() == 1);
            return cd;
        }).collect(Collectors.toList()));
        return d;
    }
}
