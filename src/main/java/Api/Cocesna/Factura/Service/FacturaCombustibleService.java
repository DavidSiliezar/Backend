package Api.Cocesna.Factura.Service;

import Api.Cocesna.Combustible.Repository.CombustibleRepository;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Factura.DTO.FacturaCombustibleDTO;
import Api.Cocesna.Factura.DTO.UltimoKmDTO;
import Api.Cocesna.Factura.Entity.FacturaCombustibleEntity;
import Api.Cocesna.Factura.Repository.FacturaCombustibleRepository;
import Api.Cocesna.Notificacion.Service.NotificacionService;
import Api.Cocesna.Sitio.Entity.SitioEntity;
import Api.Cocesna.Sitio.Repository.SitioRepository;
import Api.Cocesna.ValeControl.Service.ValeControlService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/** Facturas de combustible (datos impresos en la factura de la gasolinera). */
@Service
@Transactional(readOnly = true)
public class FacturaCombustibleService {

    /** Diferencia maxima aceptada entre galones x precio + Fovial + Cotrans y el total (redondeos de la gasolinera). */
    static final BigDecimal TOLERANCIA_SUMA = new BigDecimal("0.05");
    /** Diferencia maxima para dar por cuadradas las cargas con la factura. */
    static final BigDecimal TOLERANCIA_CARGAS = new BigDecimal("0.01");

    private final FacturaCombustibleRepository repo;
    private final VehiculoRepository vehiculoRepo;
    private final UsuarioRepository usuarioRepo;
    private final CombustibleRepository combustibleRepo;
    private final SitioRepository sitioRepo;
    private final ValeControlService vales;

    private static final Logger LOG = LoggerFactory.getLogger(FacturaCombustibleService.class);

    public FacturaCombustibleService(FacturaCombustibleRepository repo, VehiculoRepository vehiculoRepo,
                                     UsuarioRepository usuarioRepo, CombustibleRepository combustibleRepo,
                                     SitioRepository sitioRepo, ValeControlService vales) {
        this.vales = vales;
        this.repo = repo;
        this.vehiculoRepo = vehiculoRepo;
        this.usuarioRepo = usuarioRepo;
        this.combustibleRepo = combustibleRepo;
        this.sitioRepo = sitioRepo;
    }

    /** Ultimo km final registrado para la placa (null si no hay): se usa para sugerir el km inicial de la siguiente factura. */
    public UltimoKmDTO ultimoKm(Integer idVehiculo) {
        return repo.findFirstByVehiculo_IdVehiculoAndKmFinalIsNotNullOrderByFechaEmisionDescIdFacturaDesc(idVehiculo).map(f -> {
            UltimoKmDTO d = new UltimoKmDTO();
            d.setKmFinal(f.getKmFinal());
            d.setNumeroFactura(f.getNumeroFactura());
            d.setFechaEmision(f.getFechaEmision());
            return d;
        }).orElse(null);
    }

    public List<FacturaCombustibleDTO> listar(Integer idVehiculo, LocalDate desde, LocalDate hasta) {
        return repo.filtrar(idVehiculo, desde, hasta).stream().map(this::aDTO).collect(Collectors.toList());
    }

    public FacturaCombustibleDTO obtener(Integer id) {
        return aDTO(repo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Factura no encontrada con ID: " + id)));
    }

    @Transactional
    public FacturaCombustibleDTO crear(FacturaCombustibleDTO dto, String correo) {
        String numero = numeroLimpio(dto.getNumeroFactura());
        if (repo.existsByNumeroFacturaIgnoreCase(numero)) {
            throw new IllegalArgumentException("Ya existe una factura con el numero " + numero);
        }
        FacturaCombustibleEntity f = new FacturaCombustibleEntity();
        aplicar(f, dto, numero);
        f.setRegistradaPor(usuarioRepo.findByCorreoIgnoreCase(correo).orElse(null));
        FacturaCombustibleEntity guardada = repo.save(f);
        vincularVales(guardada, null);
        return aDTO(guardada);
    }

    @Transactional
    public FacturaCombustibleDTO actualizar(Integer id, FacturaCombustibleDTO dto) {
        FacturaCombustibleEntity f = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Factura no encontrada con ID: " + id));
        String numero = numeroLimpio(dto.getNumeroFactura());
        repo.findByNumeroFacturaIgnoreCase(numero).ifPresent(otra -> {
            if (!otra.getIdFactura().equals(id)) throw new IllegalArgumentException("Ya existe una factura con el numero " + numero);
        });
        String cuponesAntes = f.getCupones();
        aplicar(f, dto, numero);
        FacturaCombustibleEntity guardada = repo.save(f);
        vincularVales(guardada, cuponesAntes);
        return aDTO(guardada);
    }

    @Transactional
    public void eliminar(Integer id) {
        FacturaCombustibleEntity f = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Factura no encontrada con ID: " + id));
        try {
            vales.liberarDeFactura(id);   // los vales ligados a la factura vuelven a quedar disponibles
        } catch (RuntimeException e) {
            LOG.warn("No se pudieron liberar los vales de la factura {}: {}", id, e.getMessage());
        }
        repo.delete(f);
    }

    /**
     * Los codigos escritos en "cupones" quedan ligados a la factura como vales usados (control de inventario).
     * Solo se consulta el inventario si la factura tiene o tenia cupones; un fallo ahi no impide guardar la factura.
     */
    private void vincularVales(FacturaCombustibleEntity f, String cuponesAntes) {
        if ((cuponesAntes == null || cuponesAntes.isBlank()) && (f.getCupones() == null || f.getCupones().isBlank())) return;
        try {
            vales.sincronizarConFactura(f);
        } catch (RuntimeException e) {
            LOG.warn("No se pudieron ligar los vales de la factura {}: {}", f.getNumeroFactura(), e.getMessage());
        }
    }

    // ------------------------------------------------------------------ validacion

    private void aplicar(FacturaCombustibleEntity f, FacturaCombustibleDTO dto, String numero) {
        if (dto.getFechaEmision().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("La fecha de emision no puede ser futura");
        }
        // Una factura es de una placa O de un sitio (planta de emergencia), nunca de los dos ni de ninguno.
        if (dto.getIdVehiculo() == null && dto.getIdSitio() == null) {
            throw new IllegalArgumentException("Elige la placa del vehiculo o el sitio (planta) de la factura");
        }
        if (dto.getIdVehiculo() != null && dto.getIdSitio() != null) {
            throw new IllegalArgumentException("La factura es de una placa o de un sitio, no de los dos");
        }
        VehiculoEntity vehiculo = null;
        SitioEntity sitio = null;
        if (dto.getIdVehiculo() != null) {
            vehiculo = vehiculoRepo.findById(dto.getIdVehiculo())
                    .orElseThrow(() -> new ResourceNotFoundException("Vehiculo no encontrado con ID: " + dto.getIdVehiculo()));
        } else {
            sitio = sitioRepo.findById(dto.getIdSitio())
                    .orElseThrow(() -> new ResourceNotFoundException("Sitio no encontrado con ID: " + dto.getIdSitio()));
        }

        // Kilometraje: solo en facturas de vehiculo, los dos valores juntos y el final no menor que el inicial.
        Double kmInicial = dto.getKmInicial();
        Double kmFinal = dto.getKmFinal();
        if (sitio != null && (kmInicial != null || kmFinal != null)) {
            throw new IllegalArgumentException("Las facturas de un sitio no llevan kilometraje");
        }
        if ((kmInicial == null) != (kmFinal == null)) {
            throw new IllegalArgumentException("Escribe el km inicial y el km final (los dos o ninguno)");
        }
        if (kmInicial != null && kmFinal < kmInicial) {
            throw new IllegalArgumentException("El km final (" + formatoKm(kmFinal) + ") no puede ser menor que el km inicial (" + formatoKm(kmInicial) + ")");
        }

        String mesLiquidacion = mesDeLiquidacion(dto);

        BigDecimal esperado = dto.getGalones().multiply(dto.getPrecioGalon())
                .add(dto.getFovial()).add(dto.getCotrans());
        BigDecimal diferencia = esperado.subtract(dto.getTotal()).abs();
        if (diferencia.compareTo(TOLERANCIA_SUMA) > 0) {
            throw new IllegalArgumentException("El total de la factura no concuerda: galones x precio + Fovial + Cotrans = $"
                    + esperado.setScale(2, RoundingMode.HALF_UP) + " pero el total es $" + dto.getTotal().setScale(2, RoundingMode.HALF_UP));
        }
        f.setNumeroFactura(numero);
        f.setFechaEmision(dto.getFechaEmision());
        f.setVehiculo(vehiculo);
        f.setSitio(sitio);
        f.setKmInicial(kmInicial);
        f.setKmFinal(kmFinal);
        f.setMesLiquidacion(mesLiquidacion);
        f.setTipoCombustible(vacioANulo(dto.getTipoCombustible()));
        f.setGalones(dto.getGalones().setScale(4, RoundingMode.HALF_UP));
        f.setPrecioGalon(dto.getPrecioGalon().setScale(4, RoundingMode.HALF_UP));
        f.setFovial(dto.getFovial().setScale(4, RoundingMode.HALF_UP));
        f.setCotrans(dto.getCotrans().setScale(4, RoundingMode.HALF_UP));
        f.setTotal(dto.getTotal().setScale(2, RoundingMode.HALF_UP));
        f.setCupones(vacioANulo(dto.getCupones()));
    }

    /**
     * Mes en que se liquida la factura. Sin dato, es el mes de emision. Una factura anterior puede liquidarse en un mes
     * posterior (conserva su precio original), pero nunca antes de emitirse ni en un mes que aun no llega.
     */
    private static String mesDeLiquidacion(FacturaCombustibleDTO dto) {
        YearMonth emision = YearMonth.from(dto.getFechaEmision());
        String texto = dto.getMesLiquidacion() == null ? "" : dto.getMesLiquidacion().trim();
        if (texto.isEmpty()) return emision.toString();
        YearMonth mes = YearMonth.parse(texto);
        if (mes.isBefore(emision)) {
            throw new IllegalArgumentException("El mes de liquidacion no puede ser anterior al mes de emision de la factura");
        }
        if (mes.isAfter(YearMonth.now())) {
            throw new IllegalArgumentException("El mes de liquidacion no puede ser un mes que aun no llega");
        }
        return mes.toString();
    }

    private static String formatoKm(Double km) {
        return km == km.longValue() ? String.valueOf(km.longValue()) : String.valueOf(km);
    }

    private static String numeroLimpio(String numero) {
        String n = numero == null ? "" : numero.trim();
        if (n.isEmpty()) throw new IllegalArgumentException("El numero de factura es obligatorio");
        return n;
    }

    private static String vacioANulo(String texto) {
        if (texto == null) return null;
        String t = texto.trim().replaceAll("\\s+", " ");
        return t.isEmpty() ? null : t;
    }

    // ------------------------------------------------------------------ DTO

    FacturaCombustibleDTO aDTO(FacturaCombustibleEntity f) {
        FacturaCombustibleDTO d = new FacturaCombustibleDTO();
        d.setIdFactura(f.getIdFactura());
        d.setNumeroFactura(f.getNumeroFactura());
        d.setFechaEmision(f.getFechaEmision());
        VehiculoEntity v = f.getVehiculo();
        if (v != null) {
            d.setIdVehiculo(v.getIdVehiculo());
            d.setPlaca(v.getPlaca());
        }
        SitioEntity s = f.getSitio();
        if (s != null) {
            d.setIdSitio(s.getIdSitio());
            d.setNombreSitio(s.getNombre());
        }
        d.setKmInicial(f.getKmInicial());
        d.setKmFinal(f.getKmFinal());
        if (f.getKmInicial() != null && f.getKmFinal() != null) {
            d.setKmRecorridos(BigDecimal.valueOf(f.getKmFinal() - f.getKmInicial()).setScale(1, RoundingMode.HALF_UP).doubleValue());
        }
        d.setMesLiquidacion(f.getMesLiquidacion());
        d.setTipoCombustible(f.getTipoCombustible());
        d.setGalones(f.getGalones());
        d.setPrecioGalon(f.getPrecioGalon());
        d.setFovial(f.getFovial());
        d.setCotrans(f.getCotrans());
        d.setTotal(f.getTotal());
        d.setCupones(f.getCupones());
        UsuarioEntity u = f.getRegistradaPor();
        if (u != null) d.setRegistradaPor(NotificacionService.nombreCompleto(u));
        d.setFechaRegistro(f.getFechaRegistro());
        if (v != null && f.getFechaEmision() != null && f.getTotal() != null) {
            ZoneId zona = ZoneId.systemDefault();
            Date desde = Date.from(f.getFechaEmision().minusDays(1).atStartOfDay(zona).toInstant());
            Date hasta = Date.from(f.getFechaEmision().plusDays(2).atStartOfDay(zona).toInstant());
            Double suma = combustibleRepo.sumaCargasEntre(v.getIdVehiculo(), desde, hasta);
            BigDecimal sumaCargas = BigDecimal.valueOf(suma == null ? 0.0 : suma).setScale(2, RoundingMode.HALF_UP);
            BigDecimal diferencia = f.getTotal().subtract(sumaCargas);
            d.setSumaCargas(sumaCargas);
            d.setDiferenciaCargas(diferencia);
            d.setCoincideConCargas(diferencia.abs().compareTo(TOLERANCIA_CARGAS) <= 0);
        }
        return d;
    }
}
