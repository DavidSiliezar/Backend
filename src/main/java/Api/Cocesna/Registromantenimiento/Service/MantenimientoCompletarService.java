package Api.Cocesna.Registromantenimiento.Service;

import Api.Cocesna.Credito.DTO.CreditoVehiculoDTO;
import Api.Cocesna.Credito.Service.CreditoService;
import Api.Cocesna.Detallemantenimiento.Entity.DetallemantenimientoEntity;
import Api.Cocesna.Detallemantenimiento.Repository.DetallemantenimientoRepository;
import Api.Cocesna.Estadomantenimiento.Repository.EstadomantenimientoRepository;
import Api.Cocesna.Exception.CreditoInsuficienteException;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Registromantenimiento.DTO.RegistromantenimientoDTO;
import Api.Cocesna.Registromantenimiento.Entity.RegistromantenimientoEntity;
import Api.Cocesna.Registromantenimiento.Repository.RegistromantenimientoRepository;
import Api.Cocesna.Servicios.Entity.ServicioEntity;
import Api.Cocesna.Servicios.Repository.ServicioRepository;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

@Service
public class MantenimientoCompletarService {

    private static final int ESTADO_COMPLETADO = 3;
    private static final int ESTADO_DENEGADO = 4;
    private static final BigDecimal COSTO_MAXIMO = new BigDecimal("1000000");
    private static final String SERVICIO_GENERAL = "Mantenimiento General";
    private static final String[] MESES = {"enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"};

    private final RegistromantenimientoRepository repo;
    private final RegistromantenimientoService registroService;
    private final EstadomantenimientoRepository estadoRepo;
    private final DetallemantenimientoRepository detalleRepo;
    private final ServicioRepository servicioRepo;
    private final CreditoService creditoService;
    private final UsuarioRepository usuarioRepo;

    public MantenimientoCompletarService(RegistromantenimientoRepository repo,
                                         RegistromantenimientoService registroService,
                                         EstadomantenimientoRepository estadoRepo,
                                         DetallemantenimientoRepository detalleRepo,
                                         ServicioRepository servicioRepo,
                                         CreditoService creditoService,
                                         UsuarioRepository usuarioRepo) {
        this.repo = repo;
        this.registroService = registroService;
        this.estadoRepo = estadoRepo;
        this.detalleRepo = detalleRepo;
        this.servicioRepo = servicioRepo;
        this.creditoService = creditoService;
        this.usuarioRepo = usuarioRepo;
    }

    @Transactional
    public RegistromantenimientoDTO completar(Integer id, Double costoSolicitado, String correoSesion) {
        if (costoSolicitado == null || costoSolicitado.isNaN() || costoSolicitado.isInfinite() || costoSolicitado < 0) {
            throw new IllegalArgumentException("Ingresa un costo válido (cero o mayor).");
        }
        BigDecimal costo = BigDecimal.valueOf(costoSolicitado).setScale(2, RoundingMode.HALF_UP);
        if (costo.compareTo(COSTO_MAXIMO) > 0) {
            throw new IllegalArgumentException("El costo no puede superar $1,000,000.00.");
        }

        RegistromantenimientoEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Registro de mantenimiento no encontrado con ID: " + id));

        Integer estadoActual = entidad.getEstadoMantenimiento() == null ? null : entidad.getEstadoMantenimiento().getIdEstadomantenimiento();
        if (estadoActual != null && estadoActual == ESTADO_COMPLETADO) {
            throw new IllegalArgumentException("Este mantenimiento ya está completado.");
        }
        if (estadoActual != null && estadoActual == ESTADO_DENEGADO) {
            throw new IllegalArgumentException("Un mantenimiento denegado no se puede completar.");
        }
        if (entidad.getVehiculo() == null) {
            throw new IllegalArgumentException("El mantenimiento no tiene un vehículo asociado.");
        }

        ZoneId zona = ZoneId.systemDefault();
        LocalDate hoy = LocalDate.now(zona);
        Date hoyFecha = Date.from(hoy.atStartOfDay(zona).toInstant());
        LocalDate entradaOriginal = aFecha(entidad.getFechaentrada(), zona, hoy);
        LocalDate entradaFinal = entradaOriginal.isAfter(hoy) ? hoy : entradaOriginal;
        YearMonth periodoOriginal = YearMonth.from(entradaOriginal);
        YearMonth periodo = YearMonth.from(entradaFinal);

        List<DetallemantenimientoEntity> detalles = new ArrayList<>(detalleRepo.listarPorRegistro(id));
        detalles.sort(Comparator.comparing(d -> d.getIdDetallemantenimiento() == null ? Integer.MAX_VALUE : d.getIdDetallemantenimiento()));
        BigDecimal registrado = detalles.stream()
                .map(d -> d.getCosto() == null ? BigDecimal.ZERO : BigDecimal.valueOf(d.getCosto()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (costo.signum() > 0) {
            Integer idVehiculo = entidad.getVehiculo().getIdVehiculo();
            CreditoVehiculoDTO fila = creditoService.creditoMantenimientoDelVehiculo(idVehiculo, periodo);
            BigDecimal yaContado = periodoOriginal.equals(periodo) ? registrado : BigDecimal.ZERO;
            BigDecimal disponible = fila.getDisponible().add(yaContado).max(BigDecimal.ZERO);
            if (costo.compareTo(disponible) > 0) {
                String placa = fila.getPlaca() == null ? "el vehículo" : "el vehículo " + fila.getPlaca();
                String mensaje = fila.getMonto().signum() == 0
                        ? String.format(Locale.US, "%s no tiene crédito de mantenimiento asignado para %s. Asigna o cambia el crédito del conductor en Créditos para poder marcarlo como completado.", capitalizar(placa), etiqueta(periodo))
                        : String.format(Locale.US, "El costo ($%,.2f) supera el crédito de mantenimiento disponible ($%,.2f) de %s en %s. Cambia el crédito del conductor en Créditos para poder marcarlo como completado.", costo, disponible, placa, etiqueta(periodo));
                throw new CreditoInsuficienteException(mensaje, disponible, fila.getMonto(), periodo.toString());
            }
        }

        if (entradaOriginal.isAfter(hoy)) {
            entidad.setFechaentrada(hoyFecha);
        }
        Date salida = hoyFecha;
        if (entidad.getFechaentrada() != null && salida.before(entidad.getFechaentrada())) {
            salida = entidad.getFechaentrada();
        }
        entidad.setFechasalida(salida);
        entidad.setEstadoMantenimiento(estadoRepo.getReferenceById(ESTADO_COMPLETADO));
        if (entidad.getResponsable() == null && correoSesion != null && !correoSesion.isBlank()) {
            entidad.setResponsable(usuarioRepo.findByCorreoIgnoreCase(correoSesion).orElse(null));
        }

        guardarCosto(entidad, detalles, costo);
        return registroService.convertirADTO(repo.save(entidad));
    }

    private void guardarCosto(RegistromantenimientoEntity entidad, List<DetallemantenimientoEntity> detalles, BigDecimal costo) {
        if (detalles.isEmpty()) {
            if (costo.signum() > 0) {
                DetallemantenimientoEntity nuevo = new DetallemantenimientoEntity();
                nuevo.setCantidad(1);
                nuevo.setCosto(costo.doubleValue());
                nuevo.setRegistroMantenimiento(entidad);
                nuevo.setServicio(servicioGeneral());
                detalleRepo.save(nuevo);
            }
            return;
        }
        DetallemantenimientoEntity primero = detalles.get(0);
        List<DetallemantenimientoEntity> otros = detalles.subList(1, detalles.size());
        BigDecimal sumaOtros = otros.stream()
                .map(d -> d.getCosto() == null ? BigDecimal.ZERO : BigDecimal.valueOf(d.getCosto()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal restante = costo.subtract(sumaOtros);
        if (restante.signum() < 0) {
            detalleRepo.deleteAll(otros);
            restante = costo;
        }
        primero.setCosto(restante.doubleValue());
        detalleRepo.save(primero);
    }

    private ServicioEntity servicioGeneral() {
        return servicioRepo.findByNombremantenimiento(SERVICIO_GENERAL).orElseGet(() -> {
            ServicioEntity nuevo = new ServicioEntity();
            nuevo.setNombremantenimiento(SERVICIO_GENERAL);
            nuevo.setCosto(0.0);
            return servicioRepo.save(nuevo);
        });
    }

    private static LocalDate aFecha(Date fecha, ZoneId zona, LocalDate porDefecto) {
        if (fecha == null) return porDefecto;
        return new Date(fecha.getTime()).toInstant().atZone(zona).toLocalDate();
    }

    private static String etiqueta(YearMonth periodo) {
        return MESES[periodo.getMonthValue() - 1] + " " + periodo.getYear();
    }

    private static String capitalizar(String texto) {
        return texto.isEmpty() ? texto : Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }
}
