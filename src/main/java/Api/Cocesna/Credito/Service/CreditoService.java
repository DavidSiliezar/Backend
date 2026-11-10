package Api.Cocesna.Credito.Service;

import Api.Cocesna.Asignacionvehiculo.Entity.AsignacionvehiculoEntity;
import Api.Cocesna.Asignacionvehiculo.Repository.AsignacionvehiculoRepository;
import Api.Cocesna.Credito.DTO.CreditoResumenMesDTO;
import Api.Cocesna.Credito.DTO.CreditoVehiculoDTO;
import Api.Cocesna.Credito.DTO.CreditoVigenteDTO;
import Api.Cocesna.Credito.Entity.CreditoEntity;
import Api.Cocesna.Credito.Repository.CreditoRepository;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Creditos mensuales por vehiculo (Combustible y Mantenimiento).
 *
 * Credito efectivo de un vehiculo en un mes:
 *  1) la fila de ese mes ("asignado");
 *  2) si no hay, la fila del mes anterior mas reciente ("heredado");
 *  3) si tampoco hay: queda en 0.00 ("sin_asignar"). Ningun tipo de credito se asigna por defecto: el credito de
 *     combustible es opcional y solo existe si alguien lo asigna.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
public class CreditoService {

    public static final String COMBUSTIBLE = "Combustible";
    public static final String MANTENIMIENTO = "Mantenimiento";

    static final String ORIGEN_ASIGNADO = "asignado";
    static final String ORIGEN_HEREDADO = "heredado";
    static final String ORIGEN_SIN_ASIGNAR = "sin_asignar";

    private static final BigDecimal MONTO_MAXIMO = new BigDecimal("999999.99");
    private static final int MESES_FUTURO_MAXIMO = 24;
    private static final int TAMANO_PAGINA_MAXIMO = 100;
    private static final int BLOQUE_IN = 500;
    private static final int LARGO_BUSQUEDA_MAXIMO = 50;
    private static final Pattern PATRON_PERIODO = Pattern.compile("^\\d{4}-(0[1-9]|1[0-2])$");

    private final CreditoRepository repo;
    private final VehiculoRepository vehiculoRepo;
    private final UsuarioRepository usuarioRepo;
    private final AsignacionvehiculoRepository asignacionRepo;

    /** Observaciones de asignacion que no representan un vehiculo vigente del conductor. */
    private static final Set<String> OBSERVACIONES_NO_VIGENTES = Set.of("HISTORIAL_VEHICULO", "TICKET_COMBUSTIBLE");

    public CreditoService(CreditoRepository repo, VehiculoRepository vehiculoRepo, UsuarioRepository usuarioRepo,
                          AsignacionvehiculoRepository asignacionRepo) {
        this.repo = repo;
        this.vehiculoRepo = vehiculoRepo;
        this.usuarioRepo = usuarioRepo;
        this.asignacionRepo = asignacionRepo;
    }

    // ------------------------------------------------------------------
    // Lectura
    // ------------------------------------------------------------------

    /** Vehiculos (paginados y filtrables) con su credito efectivo, gastado y disponible del periodo. */
    public Page<CreditoVehiculoDTO> listar(String tipoRaw, String periodoRaw, String busqueda, int page, int size) {
        String tipo = normalizarTipo(tipoRaw);
        YearMonth periodo = parsearPeriodo(periodoRaw);
        int pagina = Math.max(page, 0);
        int tamano = Math.min(Math.max(size, 1), TAMANO_PAGINA_MAXIMO);

        Pageable pageable = PageRequest.of(pagina, tamano, Sort.by("placa").ascending());
        Page<VehiculoEntity> vehiculos = repo.buscarVehiculos(patronBusqueda(busqueda), pageable);
        List<CreditoVehiculoDTO> filas = construirFilas(tipo, periodo, vehiculos.getContent());
        return new PageImpl<>(filas, pageable, vehiculos.getTotalElements());
    }

    /** 12 meses de un anio: credito total asignado y gasto real. */
    public List<CreditoResumenMesDTO> resumenAnual(String tipoRaw, Integer anioRaw) {
        String tipo = normalizarTipo(tipoRaw);
        int anio = anioRaw != null ? anioRaw : YearMonth.now().getYear();
        if (anio < 2000 || anio > 2100) {
            throw new IllegalArgumentException("El año debe estar entre 2000 y 2100");
        }

        List<VehiculoEntity> vehiculos = repo.listarVehiculosConTipo();
        Map<Integer, TreeMap<String, CreditoEntity>> filas = agruparPorVehiculo(repo.findHastaPeriodo(tipo, anio + "-12"));

        Date desde = inicioDeMes(YearMonth.of(anio, 1));
        Date hasta = inicioDeMes(YearMonth.of(anio, 12).plusMonths(1));
        List<Object[]> gastosMes = COMBUSTIBLE.equals(tipo)
                ? repo.gastoCombustiblePorMes(desde, hasta)
                : repo.gastoMantenimientoPorMes(desde, hasta);
        Map<Integer, BigDecimal> gastoPorMes = new HashMap<>();
        for (Object[] fila : gastosMes) {
            gastoPorMes.put(((Number) fila[0]).intValue(), aMonto(fila[1]));
        }

        List<CreditoResumenMesDTO> resumen = new ArrayList<>();
        for (int mes = 1; mes <= 12; mes++) {
            String periodo = YearMonth.of(anio, mes).toString();
            BigDecimal asignado = BigDecimal.ZERO;
            for (VehiculoEntity v : vehiculos) {
                asignado = asignado.add(resolver(filas.get(v.getIdVehiculo()), periodo, tipo, v).monto());
            }
            resumen.add(new CreditoResumenMesDTO(mes, periodo, asignado,
                    gastoPorMes.getOrDefault(mes, BigDecimal.ZERO)));
        }
        return resumen;
    }

    /** Credito del mes actual de cada vehiculo, de ambos tipos. */
    public List<CreditoVigenteDTO> vigentes() {
        String periodo = YearMonth.now().toString();
        List<VehiculoEntity> vehiculos = repo.listarVehiculosConTipo();
        Map<Integer, TreeMap<String, CreditoEntity>> filasMant =
                agruparPorVehiculo(repo.findHastaPeriodo(MANTENIMIENTO, periodo));
        Map<Integer, TreeMap<String, CreditoEntity>> filasComb =
                agruparPorVehiculo(repo.findHastaPeriodo(COMBUSTIBLE, periodo));

        YearMonth actual = YearMonth.now();
        Map<Integer, BigDecimal> gastoMant = gastoPorVehiculoTodos(MANTENIMIENTO, actual);
        Map<Integer, BigDecimal> gastoComb = gastoPorVehiculoTodos(COMBUSTIBLE, actual);

        List<CreditoVigenteDTO> resultado = new ArrayList<>();
        for (VehiculoEntity v : vehiculos) {
            Resuelto mant = resolver(filasMant.get(v.getIdVehiculo()), periodo, MANTENIMIENTO, v);
            Resuelto comb = resolver(filasComb.get(v.getIdVehiculo()), periodo, COMBUSTIBLE, v);
            CreditoVigenteDTO dto = new CreditoVigenteDTO();
            dto.setIdVehiculo(v.getIdVehiculo());
            dto.setMantenimiento(mant.monto());
            dto.setOrigenMantenimiento(mant.origen());
            dto.setCombustible(comb.monto());
            dto.setOrigenCombustible(comb.origen());
            dto.setGastoMantenimiento(gastoMant.getOrDefault(v.getIdVehiculo(), BigDecimal.ZERO));
            dto.setGastoCombustible(gastoComb.getOrDefault(v.getIdVehiculo(), BigDecimal.ZERO));
            resultado.add(dto);
        }
        return resultado;
    }

    /**
     * Creditos (Combustible y Mantenimiento) del mes del vehiculo asignado al usuario autenticado. Solo lectura.
     * Devuelve dos filas (Combustible, Mantenimiento) o una lista vacia si no tiene vehiculo asignado.
     */
    public List<CreditoVehiculoDTO> creditosDelVehiculoAsignado(String correo, String periodoRaw) {
        YearMonth periodo = parsearPeriodo(periodoRaw);
        UsuarioEntity usuario = correo == null ? null : usuarioRepo.findByCorreo(correo).orElse(null);
        if (usuario == null) return Collections.emptyList();

        VehiculoEntity vehiculo = asignacionRepo.findByUsuarioId(usuario.getIdUsuario()).stream()
                .filter(a -> a.getObservaciones() == null || !OBSERVACIONES_NO_VIGENTES.contains(a.getObservaciones()))
                .map(AsignacionvehiculoEntity::getVehiculo)
                .filter(v -> v != null)
                .findFirst()
                .orElse(null);
        if (vehiculo == null) return Collections.emptyList();

        List<CreditoVehiculoDTO> filas = new ArrayList<>();
        filas.addAll(construirFilas(COMBUSTIBLE, periodo, List.of(vehiculo)));
        filas.addAll(construirFilas(MANTENIMIENTO, periodo, List.of(vehiculo)));
        return filas;
    }

    /**
     * Resumen por vehiculo de un mes: todos los vehiculos con credito o gasto, ordenados de mayor a menor gasto.
     * Alimenta el "Ver resumen" de la grafica de creditos mensuales.
     */
    public List<CreditoVehiculoDTO> resumenPorVehiculo(String tipoRaw, String periodoRaw) {
        String tipo = normalizarTipo(tipoRaw);
        YearMonth periodo = parsearPeriodo(periodoRaw);
        List<CreditoVehiculoDTO> filas = new ArrayList<>(construirFilas(tipo, periodo, repo.listarVehiculosConTipo()));
        filas.removeIf(f -> f.getMonto().signum() == 0 && f.getGastado().signum() == 0);
        filas.sort((a, b) -> {
            int porGasto = b.getGastado().compareTo(a.getGastado());
            return porGasto != 0 ? porGasto : String.valueOf(a.getPlaca()).compareTo(String.valueOf(b.getPlaca()));
        });
        return filas;
    }

    // ------------------------------------------------------------------
    // Escritura
    // ------------------------------------------------------------------

    /** Crea o actualiza el credito de un vehiculo en un mes. Solo el mes actual y los futuros son editables. */
    @Transactional
    public CreditoVehiculoDTO asignar(String tipoRaw, Integer idVehiculo, String periodoRaw, BigDecimal monto,
                                      String correoUsuario) {
        String tipo = normalizarTipo(tipoRaw);
        if (periodoRaw == null || periodoRaw.isBlank()) {
            throw new IllegalArgumentException("El periodo es obligatorio (formato YYYY-MM)");
        }
        YearMonth periodo = parsearPeriodo(periodoRaw);
        YearMonth actual = YearMonth.now();
        if (periodo.isBefore(actual)) {
            throw new IllegalArgumentException("Los meses anteriores son de solo lectura: solo se pueden editar el mes actual y los futuros");
        }
        if (periodo.isAfter(actual.plusMonths(MESES_FUTURO_MAXIMO))) {
            throw new IllegalArgumentException("Solo se pueden asignar créditos hasta " + MESES_FUTURO_MAXIMO + " meses por adelantado");
        }
        validarMonto(monto);

        VehiculoEntity vehiculo = vehiculoRepo.findById(idVehiculo)
                .orElseThrow(() -> new ResourceNotFoundException("Vehículo no encontrado con ID: " + idVehiculo));

        UsuarioEntity usuario = correoUsuario != null ? usuarioRepo.findByCorreo(correoUsuario).orElse(null) : null;
        BigDecimal montoFinal = monto.setScale(2, RoundingMode.UNNECESSARY);

        CreditoEntity credito = repo.findByVehiculo_IdVehiculoAndTipoAndPeriodo(idVehiculo, tipo, periodo.toString())
                .orElseGet(() -> {
                    CreditoEntity nuevo = new CreditoEntity();
                    nuevo.setVehiculo(vehiculo);
                    nuevo.setTipo(tipo);
                    nuevo.setPeriodo(periodo.toString());
                    return nuevo;
                });
        credito.setMonto(montoFinal);
        credito.setUsuarioActualizo(usuario);
        credito.setFechaActualizacion(new Date());
        repo.save(credito);
        log.info("Crédito {} {} del vehículo {} fijado en {} por {}", tipo, periodo, idVehiculo, montoFinal, correoUsuario);

        return construirFilas(tipo, periodo, List.of(vehiculo)).get(0);
    }

    /**
     * Suma {@code monto} al credito efectivo del mes actual del vehiculo (aprobacion de una solicitud del conductor).
     * Si el mes heredaba su credito, se crea la fila del mes con el heredado + el monto.
     */
    @Transactional
    public CreditoVehiculoDTO sumarAlMesActual(String tipoRaw, Integer idVehiculo, BigDecimal monto, String correoUsuario) {
        String tipo = normalizarTipo(tipoRaw);
        if (monto == null || monto.signum() <= 0) {
            throw new IllegalArgumentException("El monto a sumar debe ser mayor a 0");
        }
        VehiculoEntity vehiculo = vehiculoRepo.findById(idVehiculo)
                .orElseThrow(() -> new ResourceNotFoundException("Vehículo no encontrado con ID: " + idVehiculo));
        YearMonth actual = YearMonth.now();
        BigDecimal efectivo = construirFilas(tipo, actual, List.of(vehiculo)).get(0).getMonto();
        BigDecimal nuevo = (efectivo == null ? BigDecimal.ZERO : efectivo).add(monto).setScale(2, RoundingMode.HALF_UP);
        return asignar(tipo, idVehiculo, actual.toString(), nuevo, correoUsuario);
    }

    // ------------------------------------------------------------------
    // Utilidades (visibles para pruebas)
    // ------------------------------------------------------------------

    /** Acepta "combustible" / "Mantenimiento" en cualquier combinacion de mayusculas. */
    public static String normalizarTipo(String tipo) {
        if (tipo != null) {
            String t = tipo.trim();
            if (COMBUSTIBLE.equalsIgnoreCase(t)) return COMBUSTIBLE;
            if (MANTENIMIENTO.equalsIgnoreCase(t)) return MANTENIMIENTO;
        }
        throw new IllegalArgumentException("Tipo de crédito inválido. Use 'Combustible' o 'Mantenimiento'");
    }

    /** null o vacio = mes actual. Formato estricto YYYY-MM. */
    public static YearMonth parsearPeriodo(String periodo) {
        if (periodo == null || periodo.isBlank()) return YearMonth.now();
        String p = periodo.trim();
        if (!PATRON_PERIODO.matcher(p).matches()) {
            throw new IllegalArgumentException("Periodo inválido. Use el formato YYYY-MM (ej. 2026-11)");
        }
        return YearMonth.parse(p);
    }

    static void validarMonto(BigDecimal monto) {
        if (monto == null) {
            throw new IllegalArgumentException("El monto del crédito es obligatorio");
        }
        if (monto.signum() < 0) {
            throw new IllegalArgumentException("El monto no puede ser negativo");
        }
        if (monto.compareTo(MONTO_MAXIMO) > 0) {
            throw new IllegalArgumentException("El monto no puede superar 999,999.99");
        }
        if (monto.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("El monto admite como máximo 2 decimales");
        }
    }

    // ------------------------------------------------------------------
    // Internos
    // ------------------------------------------------------------------

    private record Resuelto(BigDecimal monto, String origen, CreditoEntity fila) {}

    private Resuelto resolver(TreeMap<String, CreditoEntity> filas, String periodo, String tipo, VehiculoEntity v) {
        if (filas != null) {
            Map.Entry<String, CreditoEntity> entrada = filas.floorEntry(periodo);
            if (entrada != null) {
                String origen = entrada.getKey().equals(periodo) ? ORIGEN_ASIGNADO : ORIGEN_HEREDADO;
                return new Resuelto(entrada.getValue().getMonto(), origen, entrada.getValue());
            }
        }
        return new Resuelto(BigDecimal.ZERO.setScale(2), ORIGEN_SIN_ASIGNAR, null);
    }

    private Map<Integer, TreeMap<String, CreditoEntity>> agruparPorVehiculo(List<CreditoEntity> filas) {
        Map<Integer, TreeMap<String, CreditoEntity>> mapa = new HashMap<>();
        for (CreditoEntity c : filas) {
            mapa.computeIfAbsent(c.getVehiculo().getIdVehiculo(), k -> new TreeMap<>()).put(c.getPeriodo(), c);
        }
        return mapa;
    }

    private List<CreditoVehiculoDTO> construirFilas(String tipo, YearMonth periodo, List<VehiculoEntity> vehiculos) {
        if (vehiculos == null || vehiculos.isEmpty()) return Collections.emptyList();

        String periodoTexto = periodo.toString();
        List<Integer> ids = vehiculos.stream().map(VehiculoEntity::getIdVehiculo).collect(Collectors.toList());
        // Las listas IN se parten en bloques (Oracle admite como maximo 1000 elementos por IN).
        Map<Integer, TreeMap<String, CreditoEntity>> filas = new HashMap<>();
        Map<Integer, BigDecimal> gasto = new HashMap<>();
        Map<Integer, String> conductores = new HashMap<>();
        for (int i = 0; i < ids.size(); i += BLOQUE_IN) {
            List<Integer> bloque = ids.subList(i, Math.min(i + BLOQUE_IN, ids.size()));
            agruparPorVehiculo(repo.findHastaPeriodoPorVehiculos(tipo, periodoTexto, bloque))
                    .forEach(filas::put);
            gasto.putAll(gastoPorVehiculo(tipo, periodo, bloque));
            for (AsignacionvehiculoEntity a : repo.findConductoresActuales(bloque)) {
                conductores.put(a.getVehiculo().getIdVehiculo(),
                        (a.getUsuario().getNombre() + " " + a.getUsuario().getApellido()).trim());
            }
        }

        List<CreditoVehiculoDTO> resultado = new ArrayList<>();
        for (VehiculoEntity v : vehiculos) {
            Resuelto r = resolver(filas.get(v.getIdVehiculo()), periodoTexto, tipo, v);
            BigDecimal gastado = gasto.getOrDefault(v.getIdVehiculo(), BigDecimal.ZERO);

            CreditoVehiculoDTO dto = new CreditoVehiculoDTO();
            dto.setIdVehiculo(v.getIdVehiculo());
            dto.setPlaca(v.getPlaca());
            dto.setEstadoVehiculo(v.getEstado());
            if (v.getTipo() != null) {
                dto.setTipoVehiculo(v.getTipo().getNombretipo());
                if (v.getTipo().getModelo() != null) {
                    dto.setModelo(v.getTipo().getModelo().getNombremodelo());
                    if (v.getTipo().getModelo().getMarca() != null) {
                        dto.setMarca(v.getTipo().getModelo().getMarca().getNombremarca());
                    }
                }
            }
            dto.setConductor(conductores.get(v.getIdVehiculo()));
            dto.setTipo(tipo);
            dto.setPeriodo(periodoTexto);
            dto.setMonto(r.monto());
            dto.setOrigen(r.origen());
            dto.setGastado(gastado);
            dto.setDisponible(r.monto().subtract(gastado));
            if (r.fila() != null) {
                dto.setFechaActualizacion(r.fila().getFechaActualizacion());
                UsuarioEntity u = r.fila().getUsuarioActualizo();
                if (u != null) dto.setActualizadoPor((u.getNombre() + " " + u.getApellido()).trim());
            }
            resultado.add(dto);
        }
        return resultado;
    }

    private Map<Integer, BigDecimal> gastoPorVehiculo(String tipo, YearMonth periodo, List<Integer> ids) {
        Date desde = inicioDeMes(periodo);
        Date hasta = inicioDeMes(periodo.plusMonths(1));
        List<Object[]> filas = COMBUSTIBLE.equals(tipo)
                ? repo.gastoCombustiblePorVehiculo(desde, hasta, ids)
                : repo.gastoMantenimientoPorVehiculo(desde, hasta, ids);
        Map<Integer, BigDecimal> mapa = new HashMap<>();
        for (Object[] fila : filas) {
            mapa.put(((Number) fila[0]).intValue(), aMonto(fila[1]));
        }
        return mapa;
    }

    private Map<Integer, BigDecimal> gastoPorVehiculoTodos(String tipo, YearMonth periodo) {
        Date desde = inicioDeMes(periodo);
        Date hasta = inicioDeMes(periodo.plusMonths(1));
        List<Object[]> filas = COMBUSTIBLE.equals(tipo)
                ? repo.gastoCombustibleTodosLosVehiculos(desde, hasta)
                : repo.gastoMantenimientoTodosLosVehiculos(desde, hasta);
        Map<Integer, BigDecimal> mapa = new HashMap<>();
        for (Object[] fila : filas) {
            mapa.put(((Number) fila[0]).intValue(), aMonto(fila[1]));
        }
        return mapa;
    }

    private static Date inicioDeMes(YearMonth ym) {
        return Date.from(ym.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    private static BigDecimal aMonto(Object valor) {
        if (valor == null) return BigDecimal.ZERO;
        BigDecimal bd = valor instanceof BigDecimal b ? b : new BigDecimal(valor.toString());
        return bd.setScale(2, RoundingMode.HALF_UP);
    }

    private static String patronBusqueda(String busqueda) {
        String b = busqueda == null ? "" : busqueda.trim().toLowerCase(Locale.ROOT);
        if (b.length() > LARGO_BUSQUEDA_MAXIMO) b = b.substring(0, LARGO_BUSQUEDA_MAXIMO);
        return "%" + b + "%";
    }

}
