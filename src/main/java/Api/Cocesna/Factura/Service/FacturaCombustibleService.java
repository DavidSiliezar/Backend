package Api.Cocesna.Factura.Service;

import Api.Cocesna.Combustible.Repository.CombustibleRepository;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Factura.DTO.FacturaCombustibleDTO;
import Api.Cocesna.Factura.Entity.FacturaCombustibleEntity;
import Api.Cocesna.Factura.Repository.FacturaCombustibleRepository;
import Api.Cocesna.Notificacion.Service.NotificacionService;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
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

    public FacturaCombustibleService(FacturaCombustibleRepository repo, VehiculoRepository vehiculoRepo,
                                     UsuarioRepository usuarioRepo, CombustibleRepository combustibleRepo) {
        this.repo = repo;
        this.vehiculoRepo = vehiculoRepo;
        this.usuarioRepo = usuarioRepo;
        this.combustibleRepo = combustibleRepo;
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
        return aDTO(repo.save(f));
    }

    @Transactional
    public FacturaCombustibleDTO actualizar(Integer id, FacturaCombustibleDTO dto) {
        FacturaCombustibleEntity f = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Factura no encontrada con ID: " + id));
        String numero = numeroLimpio(dto.getNumeroFactura());
        repo.findByNumeroFacturaIgnoreCase(numero).ifPresent(otra -> {
            if (!otra.getIdFactura().equals(id)) throw new IllegalArgumentException("Ya existe una factura con el numero " + numero);
        });
        aplicar(f, dto, numero);
        return aDTO(repo.save(f));
    }

    @Transactional
    public void eliminar(Integer id) {
        FacturaCombustibleEntity f = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Factura no encontrada con ID: " + id));
        repo.delete(f);
    }

    // ------------------------------------------------------------------ validacion

    private void aplicar(FacturaCombustibleEntity f, FacturaCombustibleDTO dto, String numero) {
        if (dto.getFechaEmision().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("La fecha de emision no puede ser futura");
        }
        VehiculoEntity vehiculo = vehiculoRepo.findById(dto.getIdVehiculo())
                .orElseThrow(() -> new ResourceNotFoundException("Vehiculo no encontrado con ID: " + dto.getIdVehiculo()));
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
        f.setTipoCombustible(vacioANulo(dto.getTipoCombustible()));
        f.setGalones(dto.getGalones().setScale(4, RoundingMode.HALF_UP));
        f.setPrecioGalon(dto.getPrecioGalon().setScale(4, RoundingMode.HALF_UP));
        f.setFovial(dto.getFovial().setScale(4, RoundingMode.HALF_UP));
        f.setCotrans(dto.getCotrans().setScale(4, RoundingMode.HALF_UP));
        f.setTotal(dto.getTotal().setScale(2, RoundingMode.HALF_UP));
        f.setCupones(vacioANulo(dto.getCupones()));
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
