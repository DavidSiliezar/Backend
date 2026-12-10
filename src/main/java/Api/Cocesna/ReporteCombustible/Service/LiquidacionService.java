package Api.Cocesna.ReporteCombustible.Service;

import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Factura.Entity.FacturaCombustibleEntity;
import Api.Cocesna.Factura.Repository.FacturaCombustibleRepository;
import Api.Cocesna.Notificacion.Service.NotificacionService;
import Api.Cocesna.ReporteCombustible.DTO.LiquidacionDTO.*;
import Api.Cocesna.ReporteCombustible.DTO.ReporteCombustibleDTO.FilaSitio;
import Api.Cocesna.ReporteCombustible.DTO.ReporteCombustibleDTO.Plantas;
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
        // Puro, ajustado y plantas usan una sola carga de la historia (antes eran cuatro).
        boolean carga = reportes.abrirCargaCompartida();
        try {
            return cuadreConDatos(mes, objetivoManual);
        } finally {
            reportes.cerrarCargaCompartida(carga);
        }
    }

    private Cuadre cuadreConDatos(YearMonth mes, Double objetivoManual) {
        Sitios puro = reportes.sitios(mes, false);
        Sitios ajustado = reportes.sitios(mes, true);
        Map<String, Acum> base = acumular(puro), adj = acumular(ajustado);
        Map<String, VehiculoEntity> porPlaca = vehiculoRepo.findAll().stream()
                .filter(v -> v.getPlaca() != null).collect(Collectors.toMap(v -> v.getPlaca().toUpperCase(), v -> v, (a, b) -> a));
        Map<Integer, AjusteLiquidacionEntity> ajustes = ajusteRepo.findByMesOrderByIdAjusteAsc(mes.toString()).stream()
                .collect(Collectors.toMap(a -> a.getVehiculo().getIdVehiculo(), a -> a, (a, b) -> b));

        double totalVehiculos = adj.values().stream().mapToDouble(x -> x.valor).sum();
        Plantas plantasDelMes = reportes.plantas(mes);
        double totalPlantas = plantasDelMes == null || plantasDelMes.total() == null ? 0 : plantasDelMes.total();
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
        // Diferencia 2: contra el total de las facturas del mes
        double[] facturasMes = totalFacturasDelMes(mes);   // {suma, cantidad}
        Double totalFacturas = facturasMes[1] == 0 ? null : facturasMes[0];
        // Vales usados que no alcanzan a cubrir las facturas del mes: faltan vales por registrar, asi que no sirven para cuadrar
        // (se cuadra contra las facturas). Un valor escrito a mano o los vales aprobados del mes si se respetan.
        if ("valesUsados".equals(origen) && totalFacturas != null && objetivo + TOLERANCIA < totalFacturas) {
            objetivo = null;
            origen = "valesIncompletos";
        }
        Double diferencia = objetivo == null ? null : r4(objetivo - total);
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
                totalFacturas == null ? null : r4(totalFacturas), difFacturas, (long) facturasMes[1]);
    }

    /** Suma del total de las facturas que se liquidan en el mes (su mes de liquidacion, o el de emision si no tienen). Devuelve {suma, cantidad}. */
    private double[] totalFacturasDelMes(YearMonth mes) {
        String clave = mes.toString();
        double suma = 0;
        int n = 0;
        List<FacturaCombustibleEntity> todas = facturaRepo.filtrar(null, null, null);
        if (todas == null) return new double[]{0, 0};
        for (FacturaCombustibleEntity f : todas) {
            String liq = f.getMesLiquidacion();
            boolean delMes = liq != null ? clave.equals(liq) : f.getFechaEmision() != null && YearMonth.from(f.getFechaEmision()).equals(mes);
            if (!delMes || f.getTotal() == null) continue;
            suma += f.getTotal().doubleValue();
            n++;
        }
        return new double[]{suma, n};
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

    /** El cambio mas grande de un solo vehiculo dentro de la opcion: lo que se busca que sea pequeno. */
    private static double maximo(Sugerencia s) {
        return s.cambios().stream().mapToDouble(c -> Math.abs(c.cambioPorcentaje())).max().orElse(0);
    }

    private static final Comparator<Sugerencia> MAS_SUAVE =
            Comparator.<Sugerencia>comparingDouble(LiquidacionService::maximo).thenComparingDouble(s -> magnitud(s.cambios()));

    private static List<Sugerencia> mejores(List<Sugerencia> l) {
        l.sort(MAS_SUAVE);
        return l.size() > MAX_SUGERENCIAS ? new ArrayList<>(l.subList(0, MAX_SUGERENCIAS)) : l;
    }

    /**
     * Opciones para cuadrar, primero la de cambios mas pequenos. Ivette prefiere repartir entre dos o tres vehiculos con
     * cambios muy pequenos cada uno (nunca todos): se ofrece la mejor de tres, la mejor de dos y, como alternativa, la
     * mejor de un solo vehiculo (rendimiento en 2 decimales o precio en centavos). Si no se puede repartir, van las de uno.
     */
    public static List<Sugerencia> sugerirPara(List<Veh> vehiculos, double faltante, double total) {
        List<Veh> validos = vehiculos.stream().filter(v -> v.a() > 0 && v.rend() > 0 && v.valor() > 0).collect(Collectors.toList());

        List<Sugerencia> repartidas = new ArrayList<>();
        // tres vehiculos solo si queda al menos uno sin tocar
        if (validos.size() >= 4) mejorRepartido(validos, 3, faltante, total, repartidas);
        if (validos.size() >= 2) mejorRepartido(validos, 2, faltante, total, repartidas);
        // como lo hace Ivette: unos centavos de precio en uno o dos vehiculos y el resto con el rendimiento de otro
        mejorMixto(validos, faltante, total, repartidas);

        List<Sugerencia> uno = new ArrayList<>();
        for (Veh v : validos) {
            for (CambioSugerido c : opciones(v, v.valor() + faltante, 2, true)) uno.add(armar(List.of(c), total, faltante));
        }
        for (int dec = 3; dec <= 4 && uno.isEmpty() && repartidas.isEmpty(); dec++) {
            for (Veh v : validos) {
                for (CambioSugerido c : opciones(v, v.valor() + faltante, dec, false)) uno.add(armar(List.of(c), total, faltante));
            }
        }
        if (repartidas.isEmpty()) return mejores(uno);
        if (!uno.isEmpty()) repartidas.add(mejores(uno).get(0));
        return mejores(repartidas);
    }

    /** La mejor forma de repartir el faltante entre n vehiculos, con casi el mismo cambio relativo en cada uno. */
    private static void mejorRepartido(List<Veh> vehiculos, int n, double faltante, double total, List<Sugerencia> destino) {
        List<List<Veh>> grupos = new ArrayList<>();
        combinar(vehiculos, n, 0, new ArrayList<>(), grupos);
        Sugerencia mejor = null;
        for (List<Veh> grupo : grupos) {
            Sugerencia s = repartir(grupo, faltante, total);
            if (s != null && (mejor == null || MAS_SUAVE.compare(s, mejor) < 0)) mejor = s;
        }
        if (mejor != null) destino.add(mejor);
    }

    /** Centavos de precio que se pueden mover por vehiculo al combinar precio y rendimiento. */
    private static final int MAX_CENTAVOS = 3;

    private static void mejorMixto(List<Veh> vehiculos, double faltante, double total, List<Sugerencia> destino) {
        if (vehiculos.size() < 2 || faltante == 0) return;
        List<Sugerencia> halladas = new ArrayList<>();
        int maxConPrecio = vehiculos.size() >= 4 ? 2 : 1;   // junto con el que cierra, nunca se tocan todos de mas de dos
        for (int n = 1; n <= maxConPrecio; n++) {
            List<List<Veh>> grupos = new ArrayList<>();
            combinar(vehiculos, n, 0, new ArrayList<>(), grupos);
            for (List<Veh> grupo : grupos) moverPrecio(vehiculos, grupo, 0, new ArrayList<>(), faltante, faltante, total, halladas);
        }
        halladas.stream().min(MAS_SUAVE).ifPresent(destino::add);
    }

    /** Prueba 1 a MAX_CENTAVOS de precio en cada vehiculo del grupo y cierra con el rendimiento de uno que no este en el. */
    private static void moverPrecio(List<Veh> todos, List<Veh> grupo, int i, List<CambioSugerido> hechos, double resto,
                                    double faltante, double total, List<Sugerencia> res) {
        if (i == grupo.size()) {
            for (Veh cierre : todos) {
                if (grupo.contains(cierre)) continue;
                for (CambioSugerido c : opciones(cierre, cierre.valor() + resto, 2, false)) {
                    // el valor del que cierra se mueve hacia el mismo lado que el faltante
                    if (Math.signum(c.valorNuevo() - c.valorActual()) != Math.signum(faltante)) continue;
                    List<CambioSugerido> cambios = new ArrayList<>(hechos);
                    cambios.add(c);
                    res.add(armar(cambios, total, faltante));
                }
            }
            return;
        }
        Veh v = grupo.get(i);
        if (v.precio() <= 0 || v.galones() <= 0) return;
        long centavos = Math.round(v.precio() * 100);
        for (int k = 1; k <= MAX_CENTAVOS; k++) {
            double nuevo = (centavos + (long) Math.signum(faltante) * k) / 100.0;
            if (nuevo <= 0) continue;
            CambioSugerido c = cambioPrecio(v, nuevo);
            hechos.add(c);
            moverPrecio(todos, grupo, i + 1, hechos, resto - (c.valorNuevo() - c.valorActual()), faltante, total, res);
            hechos.remove(hechos.size() - 1);
        }
    }

    private static void combinar(List<Veh> todos, int n, int desde, List<Veh> actual, List<List<Veh>> res) {
        if (actual.size() == n) {
            res.add(new ArrayList<>(actual));
            return;
        }
        for (int i = desde; i < todos.size(); i++) {
            actual.add(todos.get(i));
            combinar(todos, n, i + 1, actual, res);
            actual.remove(actual.size() - 1);
        }
    }

    private static Sugerencia repartir(List<Veh> grupo, double faltante, double total) {
        double suma = grupo.stream().mapToDouble(Veh::valor).sum();
        if (suma + faltante <= 0) return null;
        double delta = suma / (suma + faltante) - 1;   // mismo % de rendimiento para todos
        // el de menor valor cierra los centavos: cada paso suyo mueve menos dinero
        List<Veh> libres = new ArrayList<>(grupo);
        libres.sort(Comparator.comparingDouble(Veh::valor).reversed());
        Veh cierre = libres.remove(libres.size() - 1);
        for (int dec = 2; dec <= 4; dec++) {
            List<Sugerencia> halladas = new ArrayList<>();
            cerrar(libres, 0, delta, new ArrayList<>(), faltante, cierre, dec, total, faltante, halladas);
            if (!halladas.isEmpty()) {
                halladas.sort(MAS_SUAVE);
                return halladas.get(0);
            }
        }
        return null;
    }

    /** Prueba rendimientos (2 decimales) cercanos al reparto parejo y cierra la diferencia con el ultimo vehiculo. */
    private static void cerrar(List<Veh> libres, int i, double delta, List<CambioSugerido> hechos, double resto, Veh cierre,
                               int decCierre, double total, double faltante, List<Sugerencia> res) {
        if (i == libres.size()) {
            for (CambioSugerido c : opciones(cierre, cierre.valor() + resto, decCierre, false)) {
                if (Math.signum(c.cambioPorcentaje()) != Math.signum(delta)) continue;   // todos hacia el mismo lado
                List<CambioSugerido> todos = new ArrayList<>(hechos);
                todos.add(c);
                res.add(armar(todos, total, faltante));
            }
            return;
        }
        Veh v = libres.get(i);
        double centro = Math.round(v.rend() * (1 + delta) * 100.0) / 100.0;
        for (int k = -3; k <= 3; k++) {
            double r = Math.round((centro + k * 0.01) * 100.0) / 100.0;
            if (r <= 0 || Math.abs(r - v.rend()) < 0.005 || Math.signum(r - v.rend()) != Math.signum(delta)) continue;
            CambioSugerido c = cambioRend(v, r);
            hechos.add(c);
            cerrar(libres, i + 1, delta, hechos, resto - (c.valorNuevo() - c.valorActual()), cierre, decCierre, total, faltante, res);
            hechos.remove(hechos.size() - 1);
        }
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
