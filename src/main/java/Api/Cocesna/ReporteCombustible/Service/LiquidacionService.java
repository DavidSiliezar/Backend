package Api.Cocesna.ReporteCombustible.Service;

import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Notificacion.Service.NotificacionService;
import Api.Cocesna.ReporteCombustible.DTO.LiquidacionDTO.*;
import Api.Cocesna.ReporteCombustible.DTO.ReporteCombustibleDTO.FilaSitio;
import Api.Cocesna.ReporteCombustible.DTO.ReporteCombustibleDTO.Sitios;
import Api.Cocesna.ReporteCombustible.DTO.ReporteCombustibleDTO.SitioReporte;
import Api.Cocesna.ReporteCombustible.Entity.AjusteLiquidacionEntity;
import Api.Cocesna.ReporteCombustible.Repository.AjusteLiquidacionRepository;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vale.Repository.SolicitudValeRepository;
import Api.Cocesna.ValeControl.Repository.ValeRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Cuadre de la liquidacion mensual. El total de las hojas de sitio (vehiculos) mas el de las plantas debe igualar el valor de
 * los vales pedidos en el mes. Cuando no cuadra, se ajusta unos centavos el PRECIO por galon de un vehiculo (desde esta pantalla
 * no se mueve el rendimiento); aqui ese ajuste queda registrado con su motivo y quien lo hizo, y se sugiere el cambio minimo.
 * La Medicion no usa estos ajustes: siempre sale con los datos reales.
 */
@Service
@Transactional(readOnly = true)
public class LiquidacionService {

    /** Un cuadre se da por logrado cuando la diferencia es menor a medio centavo. */
    static final double TOLERANCIA = 0.005;
    /** Mas de este cambio relativo de rendimiento se marca como "cambio grande" (conviene revisar los datos antes). */
    static final double CAMBIO_GRANDE = 0.10;
    private static final int MAX_SUGERENCIAS = 3;

    private final ReporteCombustibleService reportes;
    private final AjusteLiquidacionRepository ajusteRepo;
    private final SolicitudValeRepository solicitudRepo;
    private final VehiculoRepository vehiculoRepo;
    private final UsuarioRepository usuarioRepo;

    private final ValeRepository valeRepo;

    public LiquidacionService(ReporteCombustibleService reportes, AjusteLiquidacionRepository ajusteRepo,
                              SolicitudValeRepository solicitudRepo, VehiculoRepository vehiculoRepo, UsuarioRepository usuarioRepo,
                              ValeRepository valeRepo) {
        this.valeRepo = valeRepo;
        this.reportes = reportes;
        this.ajusteRepo = ajusteRepo;
        this.solicitudRepo = solicitudRepo;
        this.vehiculoRepo = vehiculoRepo;
        this.usuarioRepo = usuarioRepo;
    }

    /** Acumulado de los viajes de un vehiculo en el mes. A = suma de km x precio: el valor es A / rendimiento. */
    private static final class Acum {
        double km, valor, a, galones;
        Double rendimiento;
    }

    private static Map<String, Acum> acumular(Sitios s) {
        Map<String, Acum> res = new LinkedHashMap<>();
        for (var hoja : s.hojas()) {
            for (SitioReporte sr : hoja.sitios()) {
                for (FilaSitio f : sr.filas()) {
                    if (f.sinRendimiento() || f.valor() == null) continue;
                    Acum x = res.computeIfAbsent(f.placa(), k -> new Acum());
                    x.km += f.kmRecorridos() == null ? 0 : f.kmRecorridos();
                    x.valor += f.valor();
                    x.galones += f.galones() == null ? 0 : f.galones();
                    x.a += (f.kmRecorridos() == null ? 0 : f.kmRecorridos()) * (f.precioGalon() == null ? 0 : f.precioGalon());
                    x.rendimiento = f.rendimiento();
                }
            }
        }
        return res;
    }

    private static double r2(double v) { return Math.round(v * 100.0) / 100.0; }
    private static double r4(double v) { return Math.round(v * 10000.0) / 10000.0; }

    public Cuadre cuadre(YearMonth mes, Double objetivoManual) {
        Sitios puro = reportes.sitios(mes, false);
        Sitios ajustado = reportes.sitios(mes, true);
        Map<String, Acum> base = acumular(puro), adj = acumular(ajustado);
        Map<String, VehiculoEntity> porPlaca = vehiculoRepo.findAll().stream()
                .filter(v -> v.getPlaca() != null).collect(Collectors.toMap(v -> v.getPlaca().toUpperCase(), v -> v, (a, b) -> a));
        Map<Integer, AjusteLiquidacionEntity> ajustes = ajusteRepo.findByMesOrderByIdAjusteAsc(mes.toString()).stream()
                .collect(Collectors.toMap(a -> a.getVehiculo().getIdVehiculo(), a -> a, (a, b) -> b));

        double totalVehiculos = adj.values().stream().mapToDouble(x -> x.valor).sum();
        double totalPlantas = reportes.plantas(mes).total() == null ? 0 : reportes.plantas(mes).total();
        double total = totalVehiculos + totalPlantas;

        Double objetivo = objetivoManual;
        String origen = objetivoManual != null ? "manual" : null;
        if (objetivo == null) {
            Date desde = Date.from(mes.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
            Date hasta = Date.from(mes.plusMonths(1).atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
            BigDecimal vales = solicitudRepo.aprobadoEntre(desde, hasta);
            if (vales != null && vales.signum() > 0) { objetivo = vales.doubleValue(); origen = "vales"; }
        }
        Double diferencia = objetivo == null ? null : r4(objetivo - total);
        boolean cuadra = diferencia != null && Math.abs(diferencia) < TOLERANCIA;

        List<FilaVehiculo> filas = new ArrayList<>();
        for (Map.Entry<String, Acum> e : adj.entrySet()) {
            Acum x = e.getValue();
            Acum b = base.get(e.getKey());
            VehiculoEntity v = porPlaca.get(String.valueOf(e.getKey()).toUpperCase());
            AjusteLiquidacionEntity aj = v == null ? null : ajustes.get(v.getIdVehiculo());
            double precioMedio = x.km > 0 ? x.a / x.km : 0;
            double precioBase = b != null && b.km > 0 ? b.a / b.km : precioMedio;
            filas.add(new FilaVehiculo(v == null ? null : v.getIdVehiculo(), e.getKey(), r4(x.km),
                    b == null ? null : b.rendimiento, x.rendimiento, r4(precioBase), r4(precioMedio),
                    b == null ? null : r4(b.valor), r4(x.valor), aj != null, aj == null ? null : aj.getIdAjuste()));
        }
        filas.sort(Comparator.comparing(FilaVehiculo::placa, Comparator.nullsLast(String::compareToIgnoreCase)));

        List<Sugerencia> sugerencias = (diferencia == null || cuadra) ? List.of() : sugerir(adj, porPlaca, diferencia, total, objetivo);
        List<AjusteVista> vistas = ajustes.values().stream().map(this::aVista).sorted(Comparator.comparing(AjusteVista::idAjuste)).collect(Collectors.toList());
        double valesUsados = 0;
        long nVales = 0;
        List<Object[]> usados = valeRepo.usadosDelMes(mes.toString(), mes.atDay(1), mes.plusMonths(1).atDay(1));
        if (usados != null && !usados.isEmpty() && usados.get(0) != null && usados.get(0)[0] != null) {
            nVales = ((Number) usados.get(0)[0]).longValue();
            valesUsados = usados.get(0)[1] == null ? 0 : ((Number) usados.get(0)[1]).doubleValue();
        }
        return new Cuadre(mes.toString(), objetivo == null ? null : r4(objetivo), origen, r4(totalVehiculos), r4(totalPlantas), r4(total),
                diferencia, cuadra, filas, sugerencias, vistas, r2(valesUsados), nVales, r2(valesUsados - total));
    }

    /**
     * Para cada vehiculo, el PRECIO por galon con el que su valor cambia justo lo que falta: valor = galones x precio, asi que
     * precio nuevo = (valor + diferencia) / galones. Se redondea a centavos (2 decimales) y, si con eso queda medio centavo o mas
     * de diferencia, se usan 4 decimales. El rendimiento no se toca. Se proponen los 3 vehiculos a los que menos hay que mover
     * el precio. Cada arreglo trae {valor, galones}.
     */
    public static List<Sugerencia> sugerirPara(Map<String, double[]> vehiculos, double diferencia, double total, Map<String, Integer> ids) {
        List<Sugerencia> res = new ArrayList<>();
        for (Map.Entry<String, double[]> e : vehiculos.entrySet()) {
            double valor = e.getValue()[0], galones = e.getValue()[1];
            if (galones <= 0 || valor <= 0) continue;
            double valorObjetivo = valor + diferencia;
            if (valorObjetivo <= 0) continue;
            double actual = valor / galones;
            double nuevo = r2(valorObjetivo / galones);
            double residual = valorObjetivo - galones * nuevo;
            if (nuevo <= 0 || Math.abs(residual) >= TOLERANCIA) {
                nuevo = r4(valorObjetivo / galones);
                residual = valorObjetivo - galones * nuevo;
            }
            double cambio = (nuevo - actual) / actual;
            double valorNuevo = galones * nuevo;
            res.add(new Sugerencia(ids.get(e.getKey()), e.getKey(), r4(actual), nuevo, r4(cambio * 100), r4(valorNuevo),
                    r4(total - valor + valorNuevo), r4(residual), Math.abs(cambio) > CAMBIO_GRANDE));
        }
        res.sort(Comparator.comparingDouble(s -> Math.abs(s.cambioPorcentaje())));
        return res.size() > MAX_SUGERENCIAS ? new ArrayList<>(res.subList(0, MAX_SUGERENCIAS)) : res;
    }

    private List<Sugerencia> sugerir(Map<String, Acum> adj, Map<String, VehiculoEntity> porPlaca, double diferencia, double total, double objetivo) {
        Map<String, double[]> datos = new LinkedHashMap<>();
        Map<String, Integer> ids = new HashMap<>();
        for (Map.Entry<String, Acum> e : adj.entrySet()) {
            VehiculoEntity v = porPlaca.get(String.valueOf(e.getKey()).toUpperCase());
            if (v == null) continue;
            datos.put(e.getKey(), new double[]{e.getValue().valor, e.getValue().galones});
            ids.put(e.getKey(), v.getIdVehiculo());
        }
        return sugerirPara(datos, diferencia, total, ids);
    }

    // ------------------------------------------------------------------ ajustes

    public List<AjusteVista> ajustes(YearMonth mes) {
        return ajusteRepo.findByMesOrderByIdAjusteAsc(mes.toString()).stream().map(this::aVista).collect(Collectors.toList());
    }

    @Transactional
    public AjusteVista guardarAjuste(AjusteDTO dto, String correo) {
        if (dto.getRendimiento() == null && dto.getPrecio() == null) {
            throw new IllegalArgumentException("Escribe el rendimiento o el precio ajustado");
        }
        YearMonth mes = YearMonth.parse(dto.getMes());
        if (mes.isAfter(YearMonth.now())) throw new IllegalArgumentException("No se puede ajustar un mes que aun no llega");
        VehiculoEntity v = vehiculoRepo.findById(dto.getIdVehiculo())
                .orElseThrow(() -> new ResourceNotFoundException("Vehiculo no encontrado con ID: " + dto.getIdVehiculo()));
        AjusteLiquidacionEntity a = ajusteRepo.findByMesAndVehiculo_IdVehiculo(dto.getMes(), v.getIdVehiculo()).orElseGet(AjusteLiquidacionEntity::new);
        a.setMes(dto.getMes());
        a.setVehiculo(v);
        a.setRendimiento(dto.getRendimiento() == null ? null : dto.getRendimiento().setScale(4, RoundingMode.HALF_UP));
        a.setPrecio(dto.getPrecio() == null ? null : dto.getPrecio().setScale(4, RoundingMode.HALF_UP));
        a.setMotivo(dto.getMotivo().trim().replaceAll("\\s+", " "));
        a.setRegistradoPor(usuarioRepo.findByCorreoIgnoreCase(correo).orElse(null));
        a.setFechaRegistro(new Date());
        return aVista(ajusteRepo.save(a));
    }

    @Transactional
    public void eliminarAjuste(Integer id) {
        AjusteLiquidacionEntity a = ajusteRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Ajuste no encontrado con ID: " + id));
        ajusteRepo.delete(a);
    }

    private AjusteVista aVista(AjusteLiquidacionEntity a) {
        String quien = a.getRegistradoPor() == null ? null : NotificacionService.nombreCompleto(a.getRegistradoPor());
        return new AjusteVista(a.getIdAjuste(), a.getMes(), a.getVehiculo().getIdVehiculo(), a.getVehiculo().getPlaca(),
                a.getRendimiento() == null ? null : a.getRendimiento().doubleValue(), a.getPrecio() == null ? null : a.getPrecio().doubleValue(),
                a.getMotivo(), quien, a.getFechaRegistro());
    }
}
