package Api.Cocesna.ReporteCombustible.Service;

import Api.Cocesna.Combustible.Entity.CombustibleEntity;
import Api.Cocesna.Combustible.Repository.CombustibleRepository;
import Api.Cocesna.Factura.Entity.FacturaCombustibleEntity;
import Api.Cocesna.Factura.Repository.FacturaCombustibleRepository;
import Api.Cocesna.ReporteCombustible.DTO.ReporteCombustibleDTO.*;
import Api.Cocesna.ReporteCombustible.Entity.AjusteLiquidacionEntity;
import Api.Cocesna.ReporteCombustible.Repository.AjusteLiquidacionRepository;
import Api.Cocesna.Sitio.Entity.SitioEntity;
import Api.Cocesna.Uso.Entity.UsoVehiculoEntity;
import Api.Cocesna.Uso.Repository.UsoVehiculoRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Calculos para los Excel de combustible de administracion.
 *
 * <ul>
 *   <li><b>Medicion</b> (por vehiculo): cada factura es un llenado. Los km de ese llenado van del odometro de esa carga
 *       al odometro de la siguiente (o, si es la ultima, al ultimo km conocido). Un llenado pertenece al mes en que
 *       termina. Rendimiento = km / galones.</li>
 *   <li><b>Hojas por sitio</b>: cada salida cerrada es un viaje; galones = km / rendimiento del vehiculo en el mes;
 *       valor = galones x precio por galon (con impuestos) de la ultima factura vigente a esa fecha.</li>
 *   <li><b>Cuadre</b>: km de las salidas contra km medidos por odometro en la misma ventana.</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class ReporteCombustibleService {

    private static final ZoneId ZONA = ZoneId.systemDefault();

    private final FacturaCombustibleRepository facturaRepo;
    private final CombustibleRepository combustibleRepo;
    private final UsoVehiculoRepository usoRepo;
    private final AjusteLiquidacionRepository ajusteRepo;
    private final double toleranciaKm;
    private final String cuentaHaber;

    public ReporteCombustibleService(FacturaCombustibleRepository facturaRepo, CombustibleRepository combustibleRepo,
                                     UsoVehiculoRepository usoRepo, AjusteLiquidacionRepository ajusteRepo,
                                     @Value("${combustible.cuadre.tolerancia-km:10}") double toleranciaKm,
                                     @Value("${combustible.sap.cuenta-haber:1330000004}") String cuentaHaber) {
        this.facturaRepo = facturaRepo;
        this.combustibleRepo = combustibleRepo;
        this.usoRepo = usoRepo;
        this.ajusteRepo = ajusteRepo;
        this.toleranciaKm = toleranciaKm;
        this.cuentaHaber = cuentaHaber;
    }

    // ------------------------------------------------------------------ datos base

    /**
     * Un llenado ya con sus km. Si la factura trae km inicial y final (capturados al registrarla), esos son los km del
     * llenado y ocurrieron entre la factura anterior ({@code desde}) y la fecha de esta. Si no, se miden con el odometro
     * de las cargas: desde el llenado hasta el odometro del siguiente.
     */
    private record Llenado(FacturaCombustibleEntity factura, Double kmInicio, Double kmFinal, LocalDate desde, LocalDate fin,
                           boolean parcial) {
        double galones() { return factura.getGalones().doubleValue(); }
        Double kmTotal() { return (kmInicio == null || kmFinal == null || kmFinal < kmInicio) ? null : kmFinal - kmInicio; }

        /** true si los km vienen de la propia factura (km inicial y final capturados). */
        boolean deFactura() { return factura.getKmInicial() != null && factura.getKmFinal() != null; }

        /**
         * Mes en que cuenta el llenado. Con km de factura: su mes de liquidacion. Sin ellos se conserva la regla de siempre (el
         * mes en que termina el llenado), salvo que la factura se haya liquidado a proposito en otro mes.
         */
        YearMonth mes() {
            String liq = factura.getMesLiquidacion();
            YearMonth emision = YearMonth.from(factura.getFechaEmision());
            if (deFactura()) return liq != null ? YearMonth.parse(liq) : emision;
            if (liq != null && !liq.equals(emision.toString())) return YearMonth.parse(liq);
            return YearMonth.from(fin);
        }
    }

    private record Datos(Map<Integer, List<FacturaCombustibleEntity>> facturasPorVehiculo,
                         Map<Integer, List<CombustibleEntity>> cargasPorVehiculo,
                         Map<Integer, List<UsoVehiculoEntity>> usosPorVehiculo,
                         List<FacturaCombustibleEntity> todasLasFacturas,
                         List<UsoVehiculoEntity> todosLosUsos) {}

    /**
     * Datos de la petición en curso. Un reporte (o el cuadre de liquidación) pedía la historia completa varias veces
     * (sitios + medición, puro + ajustado...). Con esto se carga una sola vez por petición y se reutiliza.
     */
    private final ThreadLocal<Datos> datosCompartidos = new ThreadLocal<>();

    /**
     * Abre una carga compartida para el hilo actual. Devuelve true si la abrió esta llamada (y por tanto debe cerrarla
     * con {@link #cerrarCargaCompartida(boolean)}); false si ya había una abierta más arriba.
     */
    public boolean abrirCargaCompartida() {
        if (datosCompartidos.get() != null) return false;
        datosCompartidos.set(leerDatos());
        return true;
    }

    public void cerrarCargaCompartida(boolean abiertaAqui) {
        if (abiertaAqui) datosCompartidos.remove();
    }

    private Datos cargarDatos() {
        Datos compartidos = datosCompartidos.get();
        return compartidos != null ? compartidos : leerDatos();
    }

    /** Ejecuta {@code calculo} con una sola carga de datos (o la que ya esté abierta). */
    private <T> T conUnaCarga(java.util.function.Supplier<T> calculo) {
        boolean propia = abrirCargaCompartida();
        try {
            return calculo.get();
        } finally {
            cerrarCargaCompartida(propia);
        }
    }

    private Datos leerDatos() {
        List<FacturaCombustibleEntity> todas = facturaRepo.filtrar(null, null, null);
        Map<Integer, List<FacturaCombustibleEntity>> f = new LinkedHashMap<>();
        for (FacturaCombustibleEntity x : todas) {
            if (x.getVehiculo() == null) continue;   // factura de una planta (sitio): no entra en los reportes por vehiculo
            f.computeIfAbsent(x.getVehiculo().getIdVehiculo(), k -> new ArrayList<>()).add(x);
        }
        f.values().forEach(l -> l.sort(Comparator.comparing(FacturaCombustibleEntity::getFechaEmision)
                .thenComparing(FacturaCombustibleEntity::getIdFactura)));
        Map<Integer, List<CombustibleEntity>> c = new HashMap<>();
        for (CombustibleEntity x : combustibleRepo.conOdometro()) {
            if (x.getVehiculo() == null) continue;
            c.computeIfAbsent(x.getVehiculo().getIdVehiculo(), k -> new ArrayList<>()).add(x);
        }
        Map<Integer, List<UsoVehiculoEntity>> u = new HashMap<>();
        List<UsoVehiculoEntity> usos = usoRepo.paraReportes();
        for (UsoVehiculoEntity x : usos) {
            u.computeIfAbsent(x.getVehiculo().getIdVehiculo(), k -> new ArrayList<>()).add(x);
        }
        return new Datos(f, c, u, todas, usos);
    }

    private static LocalDate dia(Date d) {
        return d == null ? null : d.toInstant().atZone(ZONA).toLocalDate();
    }

    /** Odometro del llenado: la carga de esa placa del mismo dia (+-1) con odometro; si hay varias, la mayor. */
    static Double odometroDe(FacturaCombustibleEntity f, List<CombustibleEntity> cargas) {
        if (cargas == null) return null;
        Double mejor = null;
        for (CombustibleEntity c : cargas) {
            LocalDate d = dia(c.getFechacarga());
            if (d == null || c.getKmOdometro() == null) continue;
            long dif = Math.abs(ChronoUnit.DAYS.between(f.getFechaEmision(), d));
            if (dif <= 1 && (mejor == null || c.getKmOdometro() > mejor)) mejor = c.getKmOdometro();
        }
        return mejor;
    }

    /** Ultimo km conocido del vehiculo hasta esa fecha (salidas y llegadas); si no hay, el kilometraje actual. */
    static Double kmAl(VehiculoEntity v, LocalDate fecha, List<UsoVehiculoEntity> usos) {
        Double mejor = null;
        LocalDate fechaMejor = null;
        if (usos != null) {
            for (UsoVehiculoEntity u : usos) {
                LocalDate fl = dia(u.getFechaLlegada());
                if (fl != null && u.getKmLlegada() != null && !fl.isAfter(fecha) && (fechaMejor == null || fl.isAfter(fechaMejor)
                        || (fl.isEqual(fechaMejor) && u.getKmLlegada() > mejor))) {
                    mejor = u.getKmLlegada().doubleValue();
                    fechaMejor = fl;
                }
            }
        }
        return mejor != null ? mejor : v.getKilometraje();
    }

    private List<Llenado> llenados(List<FacturaCombustibleEntity> facturas, Datos datos, LocalDate hoy, LocalDate limiteAbierto) {
        List<Llenado> r = new ArrayList<>();
        for (int i = 0; i < facturas.size(); i++) {
            FacturaCombustibleEntity f = facturas.get(i);
            Integer idV = f.getVehiculo().getIdVehiculo();
            if (f.getKmInicial() != null && f.getKmFinal() != null) {
                // km capturados en la factura: son los de este llenado, entre la factura anterior y esta
                LocalDate desde = i > 0 ? facturas.get(i - 1).getFechaEmision() : f.getFechaEmision();
                r.add(new Llenado(f, f.getKmInicial(), f.getKmFinal(), desde, f.getFechaEmision(), false));
                continue;
            }
            Double ini = odometroDe(f, datos.cargasPorVehiculo().get(idV));
            if (i + 1 < facturas.size()) {
                FacturaCombustibleEntity sig = facturas.get(i + 1);
                Double fin = odometroDe(sig, datos.cargasPorVehiculo().get(idV));
                r.add(new Llenado(f, ini, fin, f.getFechaEmision(), sig.getFechaEmision(), false));
            } else {
                LocalDate fin = limiteAbierto.isAfter(hoy) ? hoy : limiteAbierto;
                if (fin.isBefore(f.getFechaEmision())) fin = f.getFechaEmision();
                r.add(new Llenado(f, ini, kmAl(f.getVehiculo(), fin, datos.usosPorVehiculo().get(idV)), f.getFechaEmision(), fin, true));
            }
        }
        return r;
    }

    /** Periodo de un llenado con km de factura y el mes en que se liquida. */
    public record Ventana(LocalDate desde, LocalDate fin, YearMonth mes, Double kmInicio, Double kmFinal) {
        public Ventana(LocalDate desde, LocalDate fin, YearMonth mes) { this(desde, fin, mes, null, null); }
    }

    /** Dias maximos entre la factura y el viaje para reconocerlo por kilometraje (frena un km mal digitado en la factura). */
    private static final long DIAS_POR_KM = 60;

    /**
     * Mes en que se liquida un viaje. Primero por kilometraje: si el odometro de salida esta dentro de los km de una factura
     * (desde su km inicial hasta antes del final), es de esa factura sin importar la fecha (en las hojas de control el viaje
     * con el km inicial puede estar anotado un dia antes de la factura). Si ninguna lo cubre, se decide por fechas.
     */
    public static YearMonth mesDelViaje(LocalDate dia, Integer kmSalida, List<Ventana> ventanas) {
        if (kmSalida != null && ventanas != null) {
            for (Ventana v : ventanas) {
                if (v.kmInicio() != null && v.kmFinal() != null && kmSalida >= v.kmInicio() && kmSalida < v.kmFinal()
                        && Math.abs(ChronoUnit.DAYS.between(v.fin(), dia)) <= DIAS_POR_KM) return v.mes();
            }
        }
        return mesDelViaje(dia, ventanas);
    }

    /**
     * Mes en que se liquida un viaje. Si el viaje cae dentro del periodo de un llenado con km de factura (entre la factura
     * anterior y esta), cuenta en el mes de liquidacion de ese llenado: asi los viajes de fines de septiembre de una factura
     * que se liquida en octubre salen en octubre, como en los libros de Ivette. Fuera de todo periodo cuenta el mes calendario.
     */
    public static YearMonth mesDelViaje(LocalDate dia, List<Ventana> ventanas) {
        if (ventanas != null) {
            for (Ventana v : ventanas) {
                boolean primera = v.desde().equals(v.fin());   // primer llenado: su propio dia tambien cuenta
                boolean dentro = !dia.isAfter(v.fin()) && (dia.isAfter(v.desde()) || (primera && dia.equals(v.desde())));
                if (dentro) return v.mes();
            }
            // Despues de la ultima factura del periodo anterior, los viajes ya son del mes siguiente si una factura de ese mes
            // empezo su periodo antes de este dia (ej.: una sola factura del 28/09 que se liquida en octubre: el viaje del 30/09).
            YearMonth siguiente = YearMonth.from(dia).plusMonths(1);
            for (Ventana v : ventanas) {
                if (v.mes().equals(siguiente) && !v.desde().isAfter(dia)) return siguiente;
            }
        }
        return YearMonth.from(dia);
    }

    /** Ventanas (periodos de llenado con km de factura) por vehiculo: la misma regla que usa la hoja de sitios. */
    private Map<Integer, List<Ventana>> ventanasPorVehiculo(Datos datos, LocalDate hoy, YearMonth mes) {
        Map<Integer, List<Ventana>> ventanas = new HashMap<>();
        datos.facturasPorVehiculo().forEach((id, facturas) -> ventanas.put(id, llenados(facturas, datos, hoy, mes.atEndOfMonth()).stream()
                .filter(Llenado::deFactura).map(l -> new Ventana(l.desde(), l.fin(), l.mes(), l.kmInicio(), l.kmFinal())).collect(Collectors.toList())));
        return ventanas;
    }

    private static Double r4(Double v) {
        return v == null ? null : Math.round(v * 10000.0) / 10000.0;
    }

    private static double d(java.math.BigDecimal b) {
        return b == null ? 0 : b.doubleValue();
    }

    // ------------------------------------------------------------------ plantas de emergencia

    /**
     * Facturas de plantas (sitios) que se liquidan en el mes, agrupadas por planta. Una factura de planta lleva sitio en
     * lugar de placa y se paga con vales como las de los vehiculos. Se agrupa por el MES DE LIQUIDACION de la factura.
     */
    public Plantas plantas(YearMonth mes) {
        String clave = mes.toString();
        Map<Integer, List<FacturaCombustibleEntity>> porSitio = new LinkedHashMap<>();
        Datos compartidos = datosCompartidos.get();
        List<FacturaCombustibleEntity> todas = compartidos != null ? compartidos.todasLasFacturas() : facturaRepo.filtrar(null, null, null);
        for (FacturaCombustibleEntity f : todas) {
            if (f.getSitio() == null || !clave.equals(f.getMesLiquidacion())) continue;
            porSitio.computeIfAbsent(f.getSitio().getIdSitio(), k -> new ArrayList<>()).add(f);
        }
        List<PlantaReporte> res = new ArrayList<>();
        double totalGeneral = 0;
        for (List<FacturaCombustibleEntity> lista : porSitio.values()) {
            lista.sort(Comparator.comparing(FacturaCombustibleEntity::getFechaEmision)
                    .thenComparing(FacturaCombustibleEntity::getIdFactura));
            SitioEntity s = lista.get(0).getSitio();
            List<FilaPlanta> filas = new ArrayList<>();
            double galones = 0, total = 0;
            for (FacturaCombustibleEntity f : lista) {
                filas.add(new FilaPlanta(f.getIdFactura(), f.getNumeroFactura(), f.getFechaEmision(), f.getTipoCombustible(),
                        d(f.getGalones()), d(f.getPrecioGalon()), d(f.getFovial()), d(f.getCotrans()), d(f.getTotal()), f.getCupones()));
                galones += d(f.getGalones());
                total += d(f.getTotal());
            }
            res.add(new PlantaReporte(s.getIdSitio(), s.getNombre(), s.getCuentaContable(), s.getCentroCosto(), s.getHojaReporte(),
                    filas, r4(galones), r4(total)));
            totalGeneral += total;
        }
        res.sort(Comparator.comparing((PlantaReporte p) -> p.nombre() == null ? "" : p.nombre(), String.CASE_INSENSITIVE_ORDER));
        return new Plantas(clave, res, r4(totalGeneral));
    }

    // ------------------------------------------------------------------ medicion

    public Medicion medicion(YearMonth mes) {
        return conUnaCarga(() -> medicion(mes, cargarDatos()));
    }

    private Medicion medicion(YearMonth mes, Datos datos) {
        LocalDate hoy = LocalDate.now();
        List<MedicionVehiculo> resultado = new ArrayList<>();
        for (List<FacturaCombustibleEntity> facturas : datos.facturasPorVehiculo().values()) {
            VehiculoEntity v = facturas.get(0).getVehiculo();
            List<Llenado> todos = llenados(facturas, datos, hoy, mes.atEndOfMonth());
            List<FilaMedicion> filas = new ArrayList<>();
            double cupones = 0, fovial = 0, cotrans = 0, galones = 0, km = 0, galonesConKm = 0;
            for (Llenado l : todos) {
                if (!l.mes().equals(mes)) continue;
                FacturaCombustibleEntity f = l.factura();
                Double kmT = l.kmTotal();
                Double rend = (kmT != null && f.getGalones().signum() > 0) ? kmT / l.galones() : null;
                double precioImp = f.getGalones().signum() > 0 ? d(f.getTotal()) / l.galones() : 0;
                filas.add(new FilaMedicion(f.getIdFactura(), f.getNumeroFactura(), f.getFechaEmision(), d(f.getTotal()),
                        d(f.getPrecioGalon()), d(f.getFovial()), d(f.getCotrans()), l.galones(), r4(precioImp),
                        l.kmInicio(), l.kmFinal(), kmT, r4(rend), kmT != null, l.parcial()));
                cupones += d(f.getTotal());
                fovial += d(f.getFovial());
                cotrans += d(f.getCotrans());
                galones += l.galones();
                if (kmT != null) { km += kmT; galonesConKm += l.galones(); }
            }
            if (filas.isEmpty()) continue;
            Double rend = galonesConKm > 0 ? km / galonesConKm : null;
            Double manual = v.getRendimientoManual();
            resultado.add(new MedicionVehiculo(v.getIdVehiculo(), v.getPlaca(), filas, r4(cupones), r4(fovial), r4(cotrans),
                    r4(galones), r4(km), r4(rend), manual, manual != null ? manual : r4(rend),
                    galones > 0 ? r4(cupones / galones) : null));
        }
        resultado.sort(Comparator.comparing(MedicionVehiculo::placa, Comparator.nullsLast(String::compareToIgnoreCase)));
        return new Medicion(mes.toString(), resultado);
    }

    // ------------------------------------------------------------------ rendimiento por periodo

    public List<FilaRendimiento> rendimiento(String periodo, LocalDate fecha) {
        LocalDate[] ventana = ventana(periodo, fecha);
        LocalDate desde = ventana[0], hasta = ventana[1];            // [desde, hasta)
        Datos datos = cargarDatos();
        LocalDate hoy = LocalDate.now();
        List<FilaRendimiento> res = new ArrayList<>();
        for (List<FacturaCombustibleEntity> facturas : datos.facturasPorVehiculo().values()) {
            VehiculoEntity v = facturas.get(0).getVehiculo();
            double km = 0, gal = 0;
            for (Llenado l : llenados(facturas, datos, hoy, hoy)) {
                Double kmT = l.kmTotal();
                if (kmT == null) continue;
                if (l.deFactura()) {   // km de la factura: cuentan completos en el periodo de su fecha
                    if (!l.fin().isBefore(desde) && l.fin().isBefore(hasta)) { km += kmT; gal += l.galones(); }
                    continue;
                }
                LocalDate ini = l.desde(), fin = l.fin();
                long dias = Math.max(1, ChronoUnit.DAYS.between(ini, fin));
                LocalDate a = ini.isAfter(desde) ? ini : desde;
                LocalDate b = fin.isBefore(hasta) ? fin : hasta;
                long solape = ChronoUnit.DAYS.between(a, b);
                if (solape <= 0) continue;
                double fraccion = Math.min(1.0, (double) solape / dias);
                km += kmT * fraccion;
                gal += l.galones() * fraccion;
            }
            Double manual = v.getRendimientoManual();
            if (gal <= 0 && manual == null) continue;
            Double rend = manual != null ? manual : (gal > 0 ? km / gal : null);
            res.add(new FilaRendimiento(v.getIdVehiculo(), v.getPlaca(), r4(km), r4(gal), r4(rend), manual != null));
        }
        res.sort(Comparator.comparing(FilaRendimiento::placa, Comparator.nullsLast(String::compareToIgnoreCase)));
        return res;
    }

    static LocalDate[] ventana(String periodo, LocalDate f) {
        String p = periodo == null ? "mes" : periodo.trim().toLowerCase();
        switch (p) {
            case "dia": return new LocalDate[]{f, f.plusDays(1)};
            case "semana": {
                LocalDate lunes = f.with(DayOfWeek.MONDAY);
                return new LocalDate[]{lunes, lunes.plusDays(7)};
            }
            case "trimestre": {
                int mesInicio = ((f.getMonthValue() - 1) / 3) * 3 + 1;
                LocalDate ini = LocalDate.of(f.getYear(), mesInicio, 1);
                return new LocalDate[]{ini, ini.plusMonths(3)};
            }
            case "anio": case "año": return new LocalDate[]{LocalDate.of(f.getYear(), 1, 1), LocalDate.of(f.getYear() + 1, 1, 1)};
            case "mes": return new LocalDate[]{f.withDayOfMonth(1), f.withDayOfMonth(1).plusMonths(1)};
            default: throw new IllegalArgumentException("Periodo no valido: use dia, semana, mes, trimestre o anio");
        }
    }

    // ------------------------------------------------------------------ cuadre

    public List<FilaCuadre> cuadre(YearMonth mes) {
        Datos datos = cargarDatos();
        LocalDate hoy = LocalDate.now();
        Set<Integer> vehiculos = new TreeSet<>(datos.facturasPorVehiculo().keySet());
        datos.usosPorVehiculo().forEach((id, usos) -> {
            if (usos.stream().anyMatch(u -> u.getFechaSalida() != null && YearMonth.from(dia(u.getFechaSalida())).equals(mes))) vehiculos.add(id);
        });
        Map<Integer, List<Ventana>> ventanas = ventanasPorVehiculo(datos, hoy, mes);
        List<FilaCuadre> res = new ArrayList<>();
        for (Integer id : vehiculos) {
            List<FacturaCombustibleEntity> facturas = datos.facturasPorVehiculo().getOrDefault(id, List.of());
            List<UsoVehiculoEntity> usos = datos.usosPorVehiculo().getOrDefault(id, List.of());
            VehiculoEntity v = !facturas.isEmpty() ? facturas.get(0).getVehiculo() : usos.get(0).getVehiculo();

            double kmCargas = 0;
            LocalDate ventanaDesde = null, ventanaHasta = null;
            int nFacturas = 0;
            for (Llenado l : llenados(facturas, datos, hoy, mes.atEndOfMonth())) {
                if (!l.mes().equals(mes) || l.kmTotal() == null) continue;
                kmCargas += l.kmTotal();
                nFacturas++;
                LocalDate ini = l.desde();
                if (ventanaDesde == null || ini.isBefore(ventanaDesde)) ventanaDesde = ini;
                if (ventanaHasta == null || l.fin().isAfter(ventanaHasta)) ventanaHasta = l.fin();
            }
            // facturas del mes que tienen km inicial pero aun no km final (se completa al registrar la siguiente)
            List<String> sinKmFinal = new ArrayList<>();
            for (FacturaCombustibleEntity fa : facturas) {
                String liq = fa.getMesLiquidacion() != null ? fa.getMesLiquidacion() : YearMonth.from(fa.getFechaEmision()).toString();
                if (liq.equals(mes.toString()) && fa.getKmInicial() != null && fa.getKmFinal() == null) sinKmFinal.add(fa.getNumeroFactura());
            }
            int nCargas = 0;
            for (CombustibleEntity c : datos.cargasPorVehiculo().getOrDefault(id, List.of())) {
                LocalDate dc = dia(c.getFechacarga());
                if (dc != null && YearMonth.from(dc).equals(mes)) nCargas++;
            }
            double kmSalidas = 0;
            if (ventanaDesde != null) {
                for (UsoVehiculoEntity u : usos) {
                    LocalDate ds = dia(u.getFechaSalida());
                    // misma regla que la hoja de sitios: el mes lo da mesDelViaje con las ventanas de los llenados
                    if (ds == null || u.getKmLlegada() == null || !mesDelViaje(ds, u.getKmSalida(), ventanas.get(id)).equals(mes)) continue;
                    kmSalidas += Math.max(0, u.getKmLlegada() - u.getKmSalida());
                }
            }
            if (ventanaDesde == null) {
                res.add(new FilaCuadre(id, v.getPlaca(), null, null, null, toleranciaKm, "SIN_DATOS", nCargas, nFacturas, sinKmFinal));
                continue;
            }
            double dif = kmCargas - kmSalidas;
            res.add(new FilaCuadre(id, v.getPlaca(), r4(kmSalidas), r4(kmCargas), r4(dif), toleranciaKm,
                    Math.abs(dif) <= toleranciaKm ? "OK" : "AVISO", nCargas, nFacturas, sinKmFinal));
        }
        res.sort(Comparator.comparing(FilaCuadre::placa, Comparator.nullsLast(String::compareToIgnoreCase)));
        return res;
    }

    /** Niveles de combustible de salida y llegada de los viajes del mes, por placa (solo lectura). */
    public List<FilaNiveles> niveles(YearMonth mes) {
        Map<Integer, List<UsoVehiculoEntity>> porVehiculo = new TreeMap<>();
        // mismo criterio de mes que el total de "km segun salidas": mesDelViaje con las ventanas de los llenados
        Datos datos = cargarDatos();
        Map<Integer, List<Ventana>> ventanas = ventanasPorVehiculo(datos, LocalDate.now(), mes);
        for (UsoVehiculoEntity u : datos.todosLosUsos()) {
            LocalDate ds = dia(u.getFechaSalida());
            if (ds == null || u.getVehiculo() == null) continue;
            if (!mesDelViaje(ds, u.getKmSalida(), ventanas.get(u.getVehiculo().getIdVehiculo())).equals(mes)) continue;
            porVehiculo.computeIfAbsent(u.getVehiculo().getIdVehiculo(), k -> new ArrayList<>()).add(u);
        }
        List<FilaNiveles> res = new ArrayList<>();
        for (List<UsoVehiculoEntity> usos : porVehiculo.values()) {
            usos.sort(Comparator.comparing(UsoVehiculoEntity::getFechaSalida));
            List<ViajeNivel> viajes = usos.stream().map(u -> new ViajeNivel(dia(u.getFechaSalida()), u.getKmSalida(), u.getKmLlegada(),
                    u.getNivelCombustibleSalida(), u.getNivelCombustibleLlegada())).collect(Collectors.toList());
            res.add(new FilaNiveles(usos.get(0).getVehiculo().getIdVehiculo(), usos.get(0).getVehiculo().getPlaca(), viajes));
        }
        res.sort(Comparator.comparing(FilaNiveles::placa, Comparator.nullsLast(String::compareToIgnoreCase)));
        return res;
    }

    // ------------------------------------------------------------------ hojas por sitio, liquidacion y SAP

    /** Precio por galon con impuestos de la ultima factura de la placa hasta esa fecha (o la primera posterior). */
    static Double precioVigente(List<FacturaCombustibleEntity> facturas, LocalDate fecha) {
        if (facturas == null || facturas.isEmpty()) return null;
        FacturaCombustibleEntity elegida = null;
        for (FacturaCombustibleEntity f : facturas) {
            if (!f.getFechaEmision().isAfter(fecha)) elegida = f; else break;
        }
        if (elegida == null) elegida = facturas.get(0);
        return elegida.getGalones().signum() > 0 ? d(elegida.getTotal()) / d(elegida.getGalones()) : null;
    }

    /**
     * Rendimiento con el que parte la liquidacion: el de la medicion sin decimales, como lo escribe Ivette en las hojas de
     * sitio (33.62 -> 33). La Medicion conserva el valor exacto.
     */
    public static Double rendimientoLiquidacion(Double medido) {
        if (medido == null) return null;
        double entero = Math.floor(medido + 1e-9);
        return entero >= 1 ? entero : medido;
    }

    /** Precio por galon con el que parte la liquidacion: a dos decimales (4.4239 -> 4.42). */
    public static Double precioLiquidacion(Double precio) {
        return precio == null ? null : Math.round(precio * 100.0) / 100.0;
    }

    public Sitios sitios(YearMonth mes) {
        return sitios(mes, true);
    }

    /**
     * Hojas por sitio, liquidacion y SAP del mes. Con {@code conAjustes} se usan los ajustes de rendimiento y precio que se
     * guardaron para cuadrar la liquidacion; sin ellos sale el calculo "puro" con los datos reales.
     */
    public Sitios sitios(YearMonth mes, boolean conAjustes) {
        return conUnaCarga(() -> sitios(mes, conAjustes, cargarDatos()));
    }

    private Sitios sitios(YearMonth mes, boolean conAjustes, Datos datos) {
        Map<Integer, AjusteLiquidacionEntity> ajustes = new HashMap<>();
        if (conAjustes) {
            for (AjusteLiquidacionEntity a : ajusteRepo.findByMesOrderByIdAjusteAsc(mes.toString())) {
                ajustes.put(a.getVehiculo().getIdVehiculo(), a);
            }
        }
        Set<String> conAjuste = new TreeSet<>();
        Map<Integer, Double> rendimientoMes = new HashMap<>();
        for (MedicionVehiculo mv : medicion(mes, datos).vehiculos()) {
            if (mv.rendimientoUsado() != null) rendimientoMes.put(mv.idVehiculo(), mv.rendimientoUsado());
        }
        List<String> advertencias = new ArrayList<>();
        Map<Integer, SitioEntity> sitios = new LinkedHashMap<>();
        Map<Integer, List<FilaSitio>> filasPorSitio = new LinkedHashMap<>();
        Set<String> sinRend = new TreeSet<>();
        List<UsoVehiculoEntity> usos = new ArrayList<>();
        datos.usosPorVehiculo().values().forEach(usos::addAll);
        usos.sort(Comparator.comparing(UsoVehiculoEntity::getFechaSalida));
        LocalDate hoy = LocalDate.now();
        Map<Integer, List<Ventana>> ventanas = ventanasPorVehiculo(datos, hoy, mes);
        for (UsoVehiculoEntity u : usos) {
            LocalDate ds = dia(u.getFechaSalida());
            if (ds == null || u.getKmLlegada() == null || u.getSitio() == null) continue;
            if (!mesDelViaje(ds, u.getKmSalida(), ventanas.get(u.getVehiculo().getIdVehiculo())).equals(mes)) continue;
            double km = Math.max(0, u.getKmLlegada() - u.getKmSalida());
            Integer idV = u.getVehiculo().getIdVehiculo();
            Double rend = u.getVehiculo().getRendimientoManual() != null ? u.getVehiculo().getRendimientoManual()
                    : rendimientoLiquidacion(rendimientoMes.get(idV));
            Double precio = precioLiquidacion(precioVigente(datos.facturasPorVehiculo().get(idV), ds));
            AjusteLiquidacionEntity aj = ajustes.get(idV);
            if (aj != null) {   // ajuste guardado para cuadrar la liquidacion: manda sobre el rendimiento y el precio calculados
                if (aj.getRendimiento() != null) rend = aj.getRendimiento().doubleValue();
                if (aj.getPrecio() != null) precio = aj.getPrecio().doubleValue();
                conAjuste.add(u.getVehiculo().getPlaca());
            }
            boolean falta = rend == null || rend <= 0 || precio == null;
            if (falta) sinRend.add(u.getVehiculo().getPlaca());
            Double galones = falta ? null : km / rend;
            Double valor = falta ? null : galones * precio;
            sitios.putIfAbsent(u.getSitio().getIdSitio(), u.getSitio());
            filasPorSitio.computeIfAbsent(u.getSitio().getIdSitio(), k -> new ArrayList<>())
                    .add(new FilaSitio(ds, u.getVehiculo().getPlaca(), r4(km), r4(rend), r4(galones), r4(precio), r4(valor), falta, u.getKmSalida(), u.getKmLlegada()));
        }
        if (!sinRend.isEmpty()) {
            advertencias.add("Sin rendimiento o sin factura para valorar los viajes de: " + String.join(", ", sinRend));
        }
        if (!conAjuste.isEmpty()) {
            advertencias.add("Se aplicaron ajustes de rendimiento o precio para cuadrar la liquidacion en: " + String.join(", ", conAjuste)
                    + " (ver el cuadre de liquidacion, donde queda el motivo de cada ajuste).");
        }

        List<SitioReporte> reportes = new ArrayList<>();
        for (SitioEntity s : sitios.values()) {
            List<FilaSitio> filas = filasPorSitio.get(s.getIdSitio());
            double total = filas.stream().mapToDouble(f -> f.valor() == null ? 0 : f.valor()).sum();
            if (s.getCentroCosto() == null) advertencias.add("El sitio \"" + s.getNombre() + "\" no tiene centro de costo");
            reportes.add(new SitioReporte(s.getIdSitio(), s.getNombre(), s.getCuentaContable(), s.getCentroCosto(), filas, r4(total)));
        }
        reportes.sort(Comparator.comparing((SitioReporte r) -> sitios.get(r.idSitio()).getOrdenReporte() == null ? 9999 : sitios.get(r.idSitio()).getOrdenReporte())
                .thenComparing(SitioReporte::nombre, String.CASE_INSENSITIVE_ORDER));

        // hojas: sitios con la misma hoja_reporte comparten hoja (Torre y DVOR)
        Map<String, List<SitioReporte>> hojas = new LinkedHashMap<>();
        for (SitioReporte r : reportes) {
            String hoja = sitios.get(r.idSitio()).getHojaReporte();
            hojas.computeIfAbsent(hoja == null || hoja.isBlank() ? r.nombre() : hoja, k -> new ArrayList<>()).add(r);
        }
        List<HojaSitios> hojasDto = hojas.entrySet().stream()
                .map(e -> new HojaSitios(e.getKey(), e.getValue(), r4(e.getValue().stream().mapToDouble(SitioReporte::total).sum())))
                .collect(Collectors.toList());

        List<LineaLiquidacion> liquidacion = reportes.stream()
                .map(r -> new LineaLiquidacion(r.idSitio(), r.nombre(), r.centroCosto(), r.total())).collect(Collectors.toList());
        List<LineaSap> sap = new ArrayList<>();
        int n = 1;
        double totalHaber = 0;
        for (SitioReporte r : reportes) {
            sap.add(new LineaSap(n++, r.idSitio(), r.nombre(), r.cuentaContable(), r.centroCosto(), r.total(), "Debe"));
            totalHaber += r.total();
        }
        return new Sitios(mes.toString(), hojasDto, liquidacion, sap, cuentaHaber, r4(totalHaber), advertencias);
    }
}
