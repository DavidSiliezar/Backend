package Api.Cocesna.ReporteCombustible.Service;

import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Factura.Entity.FacturaCombustibleEntity;
import Api.Cocesna.Factura.Repository.FacturaCombustibleRepository;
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
 * los vales del mes y el total de las facturas del mes (dos diferencias, en dolares y centavos, que deben llegar a 0.00). Si el mes ya
 * cuadra no se toca nada. Si no, se sugiere el cambio MAS PEQUENO en uno o dos vehiculos (nunca se reparte entre todos): el
 * rendimiento (km por galon) en 2 decimales o el precio en pasos de centavo. El ajuste queda registrado con su motivo, usuario y fecha.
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
    private final FacturaCombustibleRepository facturaRepo;

    public LiquidacionService(ReporteCombustibleService reportes, AjusteLiquidacionRepository ajusteRepo,
                              SolicitudValeRepository solicitudRepo, VehiculoRepository vehiculoRepo, UsuarioRepository usuarioRepo,
                              ValeRepository valeRepo, FacturaCombustibleRepository facturaRepo) {
        this.valeRepo = valeRepo;
        this.facturaRepo = facturaRepo;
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

        double valesUsados = 0;
        long nVales = 0;
        List<Object[]> usados = valeRepo.usadosDelMes(mes.toString(), mes.atDay(1), mes.plusMonths(1).atDay(1));
        if (usados != null && !usados.isEmpty() && usados.get(0) != null && usados.get(0)[0] != null) {
            nVales = ((Number) usados.get(0)[0]).longValue();
            valesUsados = usados.get(0)[1] == null ? 0 : ((Number) usados.get(0)[1]).doubleValue();
        }

        // Diferencia 1: contra los vales (valor escrito, o vales aprobados del mes, o si no hay, los vales usados en facturas)
        Double objetivo = objetivoManual;
        String origen = objetivoManual != null ? "manual" : null;
        if (objetivo == null) {
            Date desde = Date.from(mes.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
            Date hasta = Date.from(mes.plusMonths(1).atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
            BigDecimal vales = solicitudRepo.aprobadoEntre(desde, hasta);
            if (vales != null && vales.signum() > 0) { objetivo = vales.doubleValue(); origen = "vales"; }
            else if (valesUsados > 0) { objetivo = valesUsados; origen = "valesUsados"; }
        }
        Double diferencia = objetivo == null ? null : r4(objetivo - total);
        // Diferencia 2: contra el total de las facturas del mes
        Double totalFacturas = totalFacturasDelMes(mes);
        Double difFacturas = totalFacturas == null ? null : r4(totalFacturas - total);
        boolean cuadra = (diferencia != null || difFacturas != null)
                && (diferencia == null || Math.abs(diferencia) < TOLERANCIA)
                && (difFacturas == null || Math.abs(difFacturas) < TOLERANCIA);
        // Lo que falta mover: primero la diferencia contra los vales; si esa ya esta en 0.00, la de las facturas
        Double faltante = diferencia != null && Math.abs(diferencia) >= TOLERANCIA ? diferencia
                : difFacturas != null && Math.abs(difFacturas) >= TOLERANCIA ? difFacturas : null;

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

        List<Sugerencia> sugerencias = faltante == null ? List.of() : sugerir(adj, porPlaca, faltante, total);
        List<AjusteVista> vistas = ajustes.values().stream().map(this::aVista).sorted(Comparator.comparing(AjusteVista::idAjuste)).collect(Collectors.toList());
        return new Cuadre(mes.toString(), objetivo == null ? null : r4(objetivo), origen, r4(totalVehiculos), r4(totalPlantas), r4(total),
                diferencia, cuadra, filas, sugerencias, vistas, r2(valesUsados), nVales, r2(valesUsados - total),
                totalFacturas == null ? null : r4(totalFacturas), difFacturas);
    }

    /** Suma del total de las facturas que se liquidan en el mes (su mes de liquidacion, o el de emision si no tienen). Null si no hay. */
    private Double totalFacturasDelMes(YearMonth mes) {
        String clave = mes.toString();
        double suma = 0;
        int n = 0;
        List<FacturaCombustibleEntity> todas = facturaRepo.filtrar(null, null, null);
        if (todas == null) return null;
        for (FacturaCombustibleEntity f : todas) {
            String liq = f.getMesLiquidacion();
            boolean delMes = liq != null ? clave.equals(liq) : f.getFechaEmision() != null && YearMonth.from(f.getFechaEmision()).equals(mes);
            if (!delMes || f.getTotal() == null) continue;
            suma += f.getTotal().doubleValue();
            n++;
        }
        return n == 0 ? null : suma;
    }

    // ------------------------------------------------------------------ sugerencias del cambio minimo

    /** Un vehiculo del mes tal como esta hoy (ya con sus ajustes): valor, A = suma de km x precio, km y rendimiento. */
    public record Veh(Integer id, String placa, double valor, double a, double km, double rend) {
        double precio() { return km > 0 ? a / km : 0; }
        double galones() { return rend > 0 ? km / rend : 0; }
    }

    private static CambioSugerido cambioRend(Veh v, double nuevo) {
        return new CambioSugerido(v.id(), v.placa(), "RENDIMIENTO", r4(v.rend()), r4(nuevo), r4((nuevo - v.rend()) / v.rend() * 100),
                r4(v.valor()), r4(v.a() / nuevo));
    }

    private static CambioSugerido cambioPrecio(Veh v, double nuevo) {
        double precio = v.precio();
        return new CambioSugerido(v.id(), v.placa(), "PRECIO", r4(precio), r4(nuevo), r4((nuevo - precio) / precio * 100),
                r4(v.valor()), r4(v.galones() * nuevo));
    }

    /**
     * Opciones de UN vehiculo para que su valor llegue a {@code valorObjetivo} (con menos de medio centavo de diferencia):
     * rendimientos con {@code decRend} decimales y, si {@code conPrecio}, precios en pasos de centavo (4.42 -> 4.40 o 4.39).
     */
    static List<CambioSugerido> opciones(Veh v, double valorObjetivo, int decRend, boolean conPrecio) {
        List<CambioSugerido> res = new ArrayList<>();
        if (valorObjetivo <= 0 || v.a() <= 0 || v.rend() <= 0) return res;
        double paso = Math.pow(10, -decRend);
        long base = (long) Math.floor(v.a() / valorObjetivo / paso);
        for (long k = base - 3; k <= base + 4; k++) {
            double r = Math.round(k * paso * 1e6) / 1e6;
            if (r <= 0 || Math.abs(r - v.rend()) < 1e-9) continue;
            if (Math.abs(valorObjetivo - v.a() / r) < TOLERANCIA) res.add(cambioRend(v, r));
        }
        if (conPrecio && v.galones() > 0 && v.precio() > 0) {
            long bp = (long) Math.floor(valorObjetivo / v.galones() * 100);
            for (long k = bp - 3; k <= bp + 4; k++) {
                double p = k / 100.0;
                if (p <= 0 || Math.abs(p - v.precio()) < 1e-9) continue;
                if (Math.abs(valorObjetivo - v.galones() * p) < TOLERANCIA) res.add(cambioPrecio(v, p));
            }
        }
        return res;
    }

    private static double magnitud(List<CambioSugerido> cambios) {
        return cambios.stream().mapToDouble(c -> Math.abs(c.cambioPorcentaje())).sum();
    }

    private static Sugerencia armar(List<CambioSugerido> cambios, double total, double faltante) {
        double nuevo = total;
        for (CambioSugerido c : cambios) nuevo += c.valorNuevo() - c.valorActual();
        boolean grande = cambios.stream().anyMatch(c -> Math.abs(c.cambioPorcentaje()) > CAMBIO_GRANDE * 100);
        return new Sugerencia(cambios, r4(nuevo), r4(total + faltante - nuevo), grande);
    }

    private static List<Sugerencia> mejores(List<Sugerencia> l) {
        l.sort(Comparator.comparingDouble(s -> magnitud(s.cambios())));
        return l.size() > MAX_SUGERENCIAS ? new ArrayList<>(l.subList(0, MAX_SUGERENCIAS)) : l;
    }

    /**
     * El cambio mas pequeno que cuadra, de uno o dos vehiculos (nunca de todos), en este orden:
     * 1) un vehiculo, con rendimiento en 2 decimales o precio en centavos (se mezclan y se ordenan por el cambio relativo);
     * 2) si ninguno alcanza el centavo, dos vehiculos (uno se mueve unos pasos y el otro cierra lo que falta);
     * 3) si aun asi no, un vehiculo con rendimiento en 3 o 4 decimales. Se devuelven las 3 mejores.
     */
    public static List<Sugerencia> sugerirPara(List<Veh> vehiculos, double faltante, double total) {
        List<Sugerencia> uno = new ArrayList<>();
        for (Veh v : vehiculos) {
            for (CambioSugerido c : opciones(v, v.valor() + faltante, 2, true)) uno.add(armar(List.of(c), total, faltante));
        }
        if (!uno.isEmpty()) return mejores(uno);

        List<Sugerencia> dos = new ArrayList<>();
        for (Veh a : vehiculos) {
            if (a.a() <= 0 || a.rend() <= 0) continue;
            for (Veh b : vehiculos) {
                if (a == b) continue;
                Sugerencia mejor = null;
                for (int k = -40; k <= 40; k++) {
                    double r = Math.round((a.rend() + k * 0.01) * 100.0) / 100.0;
                    if (k == 0 || r <= 0) continue;
                    CambioSugerido ca = cambioRend(a, r);
                    double resto = faltante - (ca.valorNuevo() - ca.valorActual());
                    for (CambioSugerido cb : opciones(b, b.valor() + resto, 2, true)) {
                        Sugerencia s = armar(List.of(ca, cb), total, faltante);
                        if (mejor == null || magnitud(s.cambios()) < magnitud(mejor.cambios())) mejor = s;
                    }
                }
                if (mejor != null) dos.add(mejor);
            }
        }
        if (!dos.isEmpty()) {
            // la misma pareja puede salir en los dos ordenes: se queda una
            Map<String, Sugerencia> unicas = new LinkedHashMap<>();
            for (Sugerencia s : dos) {
                String clave = s.cambios().stream().map(CambioSugerido::placa).sorted().collect(Collectors.joining("|"));
                unicas.merge(clave, s, (x, y) -> magnitud(x.cambios()) <= magnitud(y.cambios()) ? x : y);
            }
            return mejores(new ArrayList<>(unicas.values()));
        }

        for (int dec : new int[]{3, 4}) {
            List<Sugerencia> fino = new ArrayList<>();
            for (Veh v : vehiculos) {
                for (CambioSugerido c : opciones(v, v.valor() + faltante, dec, false)) fino.add(armar(List.of(c), total, faltante));
            }
            if (!fino.isEmpty()) return mejores(fino);
        }
        return List.of();
    }

    private List<Sugerencia> sugerir(Map<String, Acum> adj, Map<String, VehiculoEntity> porPlaca, double faltante, double total) {
        List<Veh> vs = new ArrayList<>();
        for (Map.Entry<String, Acum> e : adj.entrySet()) {
            VehiculoEntity v = porPlaca.get(String.valueOf(e.getKey()).toUpperCase());
            Acum x = e.getValue();
            if (v == null || x.rendimiento == null || x.rendimiento <= 0) continue;
            vs.add(new Veh(v.getIdVehiculo(), e.getKey(), x.valor, x.a, x.km, x.rendimiento));
        }
        return sugerirPara(vs, faltante, total);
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
