package Api.Cocesna.ValeControl.Service;

import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Factura.Entity.FacturaCombustibleEntity;
import Api.Cocesna.Factura.Repository.FacturaCombustibleRepository;
import Api.Cocesna.Notificacion.Service.NotificacionService;
import Api.Cocesna.Sitio.Entity.SitioEntity;
import Api.Cocesna.Sitio.Repository.SitioRepository;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.ValeControl.DTO.*;
import Api.Cocesna.ValeControl.Entity.CompraValesEntity;
import Api.Cocesna.ValeControl.Entity.ValeEntity;
import Api.Cocesna.ValeControl.Repository.CompraValesRepository;
import Api.Cocesna.ValeControl.Repository.ValeRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Control digital de vales de combustible: ingreso por rango o lista, estados (disponible, asignado, usado, anulado),
 * inventario por denominacion y compras trimestrales a Puma. El correlativo es libre (no hay serie fija).
 */
@Service
@Transactional(readOnly = true)
public class ValeControlService {

    static final Set<Integer> DENOMINACIONES = Set.of(5, 10, 20);
    static final int MAX_POR_INGRESO = 500;
    private static final Pattern CODIGO = Pattern.compile("^[A-Z0-9-]{1,30}$");

    private final ValeRepository repo;
    private final CompraValesRepository compraRepo;
    private final VehiculoRepository vehiculoRepo;
    private final SitioRepository sitioRepo;
    private final FacturaCombustibleRepository facturaRepo;
    private final UsuarioRepository usuarioRepo;

    public ValeControlService(ValeRepository repo, CompraValesRepository compraRepo, VehiculoRepository vehiculoRepo,
                              SitioRepository sitioRepo, FacturaCombustibleRepository facturaRepo, UsuarioRepository usuarioRepo) {
        this.repo = repo;
        this.compraRepo = compraRepo;
        this.vehiculoRepo = vehiculoRepo;
        this.sitioRepo = sitioRepo;
        this.facturaRepo = facturaRepo;
        this.usuarioRepo = usuarioRepo;
    }

    // ------------------------------------------------------------------ codigos

    private static final Pattern PREFIJO_NUMERO = Pattern.compile("^([A-Z]*)(\\d+)$");

    /**
     * Convierte un texto en una lista de codigos. Separadores: coma, punto y coma, salto de linea o espacio.
     * Entiende los rangos como los imprime Puma: "AC10042 al AC10061", "DEL # AB 25 AL AB 29" (el "DEL" y el "#" sobran, y
     * el prefijo puede ir separado del numero) y "AB 25 AL 29" (sin repetir el prefijo). Conserva los ceros a la izquierda.
     * Si algo no se entiende (una palabra suelta, un "AL" sin codigos a los lados, prefijos distintos) lanza un error: nunca
     * se crean vales con nombres como "DEL" o "AL".
     */
    public static List<String> expandirCodigos(String texto) {
        Set<String> res = new LinkedHashSet<>();
        if (texto == null || texto.isBlank()) return new ArrayList<>(res);
        for (String parte : texto.toUpperCase().split("[,;\\n\\r]+")) {
            if (parte.isBlank() || parte.replace("#", " ").isBlank()) continue;
            List<String> items = new ArrayList<>();   // codigos (o "AL" como operador)
            String[] tokens = parte.replace("#", " ").trim().split("\\s+");
            for (int i = 0; i < tokens.length; i++) {
                String t = tokens[i];
                if (t.isEmpty() || t.equals("DEL")) continue;       // palabra de relleno de la factura
                if (t.equals("AL")) { items.add("AL"); continue; }
                // prefijo separado del numero: "AB 25" = AB25
                if (t.matches("[A-Z]+") && i + 1 < tokens.length && tokens[i + 1].matches("\\d+")) {
                    t = t + tokens[++i];
                }
                items.add(t);
            }
            if (items.isEmpty()) {
                throw new IllegalArgumentException("No se entiende el texto \"" + parte.trim().toLowerCase() + "\": escribe los codigos de los vales (por ejemplo AB25 al AB29)");
            }
            for (int i = 0; i < items.size(); i++) {
                String t = items.get(i);
                if (t.equals("AL")) {
                    throw new IllegalArgumentException("No se entiende el texto \"" + parte.trim().toLowerCase()
                            + "\": un \"al\" debe ir entre dos codigos (por ejemplo AB25 al AB29)");
                }
                boolean rango = i + 2 < items.size() && items.get(i + 1).equals("AL");
                if (rango) {
                    Matcher d = PREFIJO_NUMERO.matcher(t), h = PREFIJO_NUMERO.matcher(items.get(i + 2));
                    if (!d.matches() || !h.matches()) {
                        throw new IllegalArgumentException("No se entiende el rango \"" + parte.trim().toLowerCase() + "\"");
                    }
                    String prefijoHasta = h.group(1).isEmpty() ? d.group(1) : h.group(1);   // "AB 25 AL 29": el mismo prefijo
                    if (!d.group(1).equals(prefijoHasta)) {
                        throw new IllegalArgumentException("El rango \"" + parte.trim().toLowerCase() + "\" mezcla prefijos distintos (" + d.group(1) + " y " + prefijoHasta + ")");
                    }
                    long a = Long.parseLong(d.group(2)), b = Long.parseLong(h.group(2));
                    if (b < a) throw new IllegalArgumentException("El rango \"" + parte.trim().toLowerCase() + "\" termina antes de empezar");
                    if (b - a + 1 > MAX_POR_INGRESO) throw new IllegalArgumentException("Un rango no puede tener mas de " + MAX_POR_INGRESO + " vales");
                    int ancho = d.group(2).startsWith("0") ? d.group(2).length() : 0;
                    for (long n = a; n <= b; n++) res.add(d.group(1) + relleno(n, ancho));
                    i += 2;
                } else {
                    if (!CODIGO.matcher(t).matches() || !t.matches(".*\\d.*")) {
                        throw new IllegalArgumentException("Codigo no valido: \"" + t + "\" (letras y un numero, por ejemplo AB25; solo letras, numeros y guion, maximo 30)");
                    }
                    res.add(t);
                }
            }
        }
        return new ArrayList<>(res);
    }

    private static String relleno(long n, int ancho) {
        StringBuilder s = new StringBuilder(Long.toString(n));
        while (s.length() < ancho) s.insert(0, "0");
        return s.toString();
    }

    private static List<String> codigosDeRango(IngresoValesDTO dto) {
        if (dto.getDesde() == null || dto.getHasta() == null) throw new IllegalArgumentException("Escribe el numero inicial y el final del rango");
        if (dto.getDesde() < 0 || dto.getHasta() < dto.getDesde()) throw new IllegalArgumentException("El numero final no puede ser menor que el inicial");
        if (dto.getHasta() - dto.getDesde() + 1 > MAX_POR_INGRESO) throw new IllegalArgumentException("Un ingreso no puede pasar de " + MAX_POR_INGRESO + " vales");
        String prefijo = dto.getPrefijo() == null ? "" : dto.getPrefijo().trim().toUpperCase();
        int ancho = dto.getAncho() == null ? 0 : Math.max(0, dto.getAncho());
        List<String> res = new ArrayList<>();
        for (long n = dto.getDesde(); n <= dto.getHasta(); n++) {
            String c = prefijo + relleno(n, ancho);
            if (!CODIGO.matcher(c).matches()) {
                throw new IllegalArgumentException("Codigo no valido: \"" + c + "\" (solo letras, numeros y guion, maximo 30)");
            }
            res.add(c);
        }
        return res;
    }

    // ------------------------------------------------------------------ consulta

    public List<ValeDTO> listar(String estado, Integer denominacion, Integer idCompra, String texto) {
        String est = estado == null || estado.isBlank() ? null : estado.trim().toUpperCase();
        String q = texto == null || texto.isBlank() ? null : texto.trim().toUpperCase();
        return repo.findAllByOrderByCodigoAsc().stream()
                .filter(v -> est == null || est.equals(v.getEstado()))
                .filter(v -> denominacion == null || denominacion.equals(v.getDenominacion()))
                .filter(v -> idCompra == null || (v.getCompra() != null && idCompra.equals(v.getCompra().getIdCompra())))
                .filter(v -> q == null || v.getCodigo().contains(q)
                        || (v.getVehiculo() != null && v.getVehiculo().getPlaca() != null && v.getVehiculo().getPlaca().toUpperCase().contains(q)))
                .map(this::aDTO).collect(Collectors.toList());
    }

    public InventarioValesDTO inventario() {
        Map<Integer, Map<String, Integer>> mapa = new TreeMap<>();
        for (int d : DENOMINACIONES) mapa.put(d, new HashMap<>());
        for (Object[] f : repo.conteoPorDenominacionYEstado()) {
            mapa.computeIfAbsent(((Number) f[0]).intValue(), k -> new HashMap<>()).put((String) f[1], ((Number) f[2]).intValue());
        }
        List<InventarioValesDTO.FilaInventario> filas = new ArrayList<>();
        int total = 0;
        BigDecimal valor = BigDecimal.ZERO;
        for (Map.Entry<Integer, Map<String, Integer>> e : mapa.entrySet()) {
            Map<String, Integer> c = e.getValue();
            int disp = c.getOrDefault(ValeEntity.DISPONIBLE, 0);
            BigDecimal v = BigDecimal.valueOf((long) disp * e.getKey());
            filas.add(new InventarioValesDTO.FilaInventario(e.getKey(), disp, c.getOrDefault(ValeEntity.ASIGNADO, 0),
                    c.getOrDefault(ValeEntity.USADO, 0), c.getOrDefault(ValeEntity.ANULADO, 0), v));
            total += disp;
            valor = valor.add(v);
        }
        return new InventarioValesDTO(filas, total, valor);
    }

    // ------------------------------------------------------------------ ingreso y estados

    @Transactional
    public List<ValeDTO> ingresar(IngresoValesDTO dto, String correo) {
        if (!DENOMINACIONES.contains(dto.getDenominacion())) throw new IllegalArgumentException("La denominacion debe ser $5, $10 o $20");
        boolean porRango = dto.getDesde() != null || dto.getHasta() != null;
        List<String> codigos = porRango ? codigosDeRango(dto) : expandirCodigos(dto.getCodigos());
        if (codigos.isEmpty()) throw new IllegalArgumentException("Escribe los codigos de los vales o un rango");
        if (codigos.size() > MAX_POR_INGRESO) throw new IllegalArgumentException("Un ingreso no puede pasar de " + MAX_POR_INGRESO + " vales");

        List<String> existentes = repo.findByCodigoIn(codigos).stream().map(ValeEntity::getCodigo).sorted().collect(Collectors.toList());
        if (!existentes.isEmpty()) {
            String lista = existentes.stream().limit(8).collect(Collectors.joining(", "));
            throw new IllegalArgumentException("Ya existen " + existentes.size() + " de esos codigos: " + lista + (existentes.size() > 8 ? "..." : ""));
        }
        CompraValesEntity compra = dto.getIdCompra() == null ? null : compraRepo.findById(dto.getIdCompra())
                .orElseThrow(() -> new ResourceNotFoundException("Compra no encontrada con ID: " + dto.getIdCompra()));
        UsuarioEntity usuario = usuarioRepo.findByCorreoIgnoreCase(correo).orElse(null);
        String tipo = vacioANulo(dto.getTipo());
        String obs = vacioANulo(dto.getObservaciones());

        List<ValeEntity> nuevos = new ArrayList<>();
        for (String c : codigos) {
            ValeEntity v = new ValeEntity();
            v.setCodigo(c);
            v.setDenominacion(dto.getDenominacion());
            v.setTipo(tipo == null ? null : tipo.toUpperCase());
            v.setCompra(compra);
            v.setObservaciones(obs);
            v.setRegistradaPor(usuario);
            nuevos.add(v);
        }
        return repo.saveAll(nuevos).stream().map(this::aDTO).collect(Collectors.toList());
    }

    @Transactional
    public ValeDTO cambiarEstado(Integer id, CambioEstadoValeDTO dto) {
        ValeEntity v = repo.findByIdValeIn(List.of(id)).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Vale no encontrado con ID: " + id));
        aplicarEstado(v, dto);
        return aDTO(repo.save(v));
    }

    /** Cambia el estado de varios vales a la vez (por ejemplo asignar un talonario completo a un vehiculo). */
    @Transactional
    public List<ValeDTO> cambiarEstadoLote(CambioEstadoValeDTO dto) {
        if (dto.getIds() == null || dto.getIds().isEmpty()) throw new IllegalArgumentException("Elige al menos un vale");
        List<ValeEntity> vales = repo.findByIdValeIn(dto.getIds());
        if (vales.size() != new HashSet<>(dto.getIds()).size()) throw new ResourceNotFoundException("Alguno de los vales elegidos ya no existe");
        for (ValeEntity v : vales) aplicarEstado(v, dto);
        return repo.saveAll(vales).stream().map(this::aDTO).collect(Collectors.toList());
    }

    private void aplicarEstado(ValeEntity v, CambioEstadoValeDTO dto) {
        String destino = dto.getEstado() == null ? "" : dto.getEstado().trim().toUpperCase();
        String actual = v.getEstado();
        LocalDate fecha = dto.getFecha() != null ? dto.getFecha() : LocalDate.now();
        switch (destino) {
            case ValeEntity.ASIGNADO -> {
                if (ValeEntity.USADO.equals(actual) || ValeEntity.ANULADO.equals(actual)) {
                    throw new IllegalArgumentException("El vale " + v.getCodigo() + " esta " + actual.toLowerCase() + ": devuelvelo a disponible antes de asignarlo");
                }
                if ((dto.getIdVehiculo() == null) == (dto.getIdSitio() == null)) {
                    throw new IllegalArgumentException("Elige un vehiculo o un sitio (solo uno) para asignar el vale");
                }
                ubicar(v, dto);
                v.setFechaAsignacion(fecha);
                v.setEstado(ValeEntity.ASIGNADO);
            }
            case ValeEntity.USADO -> {
                if (ValeEntity.ANULADO.equals(actual)) throw new IllegalArgumentException("El vale " + v.getCodigo() + " esta anulado");
                if (dto.getIdVehiculo() != null && dto.getIdSitio() != null) throw new IllegalArgumentException("Elige un vehiculo o un sitio, no los dos");
                if (dto.getIdVehiculo() != null || dto.getIdSitio() != null) ubicar(v, dto);
                if (dto.getIdFactura() != null) {
                    v.setFactura(facturaRepo.findById(dto.getIdFactura())
                            .orElseThrow(() -> new ResourceNotFoundException("Factura no encontrada con ID: " + dto.getIdFactura())));
                }
                v.setFechaUso(fecha);
                v.setEstado(ValeEntity.USADO);
            }
            case ValeEntity.ANULADO -> {
                if (ValeEntity.USADO.equals(actual)) {
                    throw new IllegalArgumentException("El vale " + v.getCodigo() + " ya se uso: devuelvelo a disponible antes de anularlo");
                }
                limpiar(v);
                v.setEstado(ValeEntity.ANULADO);
            }
            case ValeEntity.DISPONIBLE -> {
                limpiar(v);
                v.setEstado(ValeEntity.DISPONIBLE);
            }
            default -> throw new IllegalArgumentException("Estado no valido: use ASIGNADO, USADO, ANULADO o DISPONIBLE");
        }
        if (dto.getObservaciones() != null) v.setObservaciones(vacioANulo(dto.getObservaciones()));
    }

    private void ubicar(ValeEntity v, CambioEstadoValeDTO dto) {
        v.setVehiculo(null);
        v.setSitio(null);
        if (dto.getIdVehiculo() != null) {
            v.setVehiculo(vehiculoRepo.findById(dto.getIdVehiculo())
                    .orElseThrow(() -> new ResourceNotFoundException("Vehiculo no encontrado con ID: " + dto.getIdVehiculo())));
        } else {
            v.setSitio(sitioRepo.findById(dto.getIdSitio())
                    .orElseThrow(() -> new ResourceNotFoundException("Sitio no encontrado con ID: " + dto.getIdSitio())));
        }
    }

    private static void limpiar(ValeEntity v) {
        v.setVehiculo(null);
        v.setSitio(null);
        v.setFactura(null);
        v.setFechaAsignacion(null);
        v.setFechaUso(null);
    }

    @Transactional
    public void eliminar(Integer id) {
        ValeEntity v = repo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Vale no encontrado con ID: " + id));
        if (!ValeEntity.DISPONIBLE.equals(v.getEstado())) {
            throw new IllegalArgumentException("Solo se puede eliminar un vale disponible (para corregir un error de captura); los demas se anulan");
        }
        repo.delete(v);
    }

    // ------------------------------------------------------------------ compras a Puma

    public List<CompraValesDTO> listarCompras() {
        Map<Integer, int[]> conteo = new HashMap<>();   // idCompra -> {total, disponibles}
        for (Object[] f : repo.conteoPorCompraYEstado()) {
            int[] c = conteo.computeIfAbsent(((Number) f[0]).intValue(), k -> new int[2]);
            int n = ((Number) f[2]).intValue();
            c[0] += n;
            if (ValeEntity.DISPONIBLE.equals(f[1])) c[1] += n;
        }
        return compraRepo.findAllByOrderByFechaCompraDescIdCompraDesc().stream().map(c -> {
            CompraValesDTO d = aDTO(c);
            int[] n = conteo.getOrDefault(c.getIdCompra(), new int[2]);
            d.setTotalVales(n[0]);
            d.setValesDisponibles(n[1]);
            return d;
        }).collect(Collectors.toList());
    }

    @Transactional
    public CompraValesDTO crearCompra(CompraValesDTO dto, String correo) {
        CompraValesEntity c = new CompraValesEntity();
        aplicarCompra(c, dto);
        c.setRegistradaPor(usuarioRepo.findByCorreoIgnoreCase(correo).orElse(null));
        return aDTO(compraRepo.save(c));
    }

    /** Corrige una compra (fecha, trimestre, monto, referencia u observaciones). Quien la registro y cuando no cambian. */
    @Transactional
    public CompraValesDTO editarCompra(Integer id, CompraValesDTO dto) {
        CompraValesEntity c = compraRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Compra no encontrada con ID: " + id));
        aplicarCompra(c, dto);
        return aDTO(compraRepo.save(c));
    }

    private void aplicarCompra(CompraValesEntity c, CompraValesDTO dto) {
        if (dto.getFechaCompra().isAfter(LocalDate.now())) throw new IllegalArgumentException("La fecha de la compra no puede ser futura");
        c.setFechaCompra(dto.getFechaCompra());
        c.setTrimestre(dto.getTrimestre() != null ? dto.getTrimestre() : trimestreDe(dto.getFechaCompra()));
        c.setMonto(dto.getMonto().setScale(2, java.math.RoundingMode.HALF_UP));
        c.setReferencia(vacioANulo(dto.getReferencia()));
        c.setObservaciones(vacioANulo(dto.getObservaciones()));
    }

    @Transactional
    public void eliminarCompra(Integer id) {
        CompraValesEntity c = compraRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Compra no encontrada con ID: " + id));
        if (repo.countByCompra_IdCompra(id) > 0) {
            throw new IllegalArgumentException("La compra tiene vales registrados; no se puede eliminar");
        }
        compraRepo.delete(c);
    }

    static String trimestreDe(LocalDate f) {
        return f.getYear() + "-T" + ((f.getMonthValue() - 1) / 3 + 1);
    }

    // ------------------------------------------------------------------ vinculo con las facturas

    /**
     * Liga con la factura los vales escritos en su campo "cupones" (los marca USADO). Primero libera los que
     * tenia ligados, asi que sirve tambien al editar. Los codigos que no existen en el inventario se ignoran.
     * Devuelve cuantos vales quedaron ligados.
     */
    @Transactional(noRollbackFor = Exception.class)
    public int sincronizarConFactura(FacturaCombustibleEntity f) {
        for (ValeEntity previo : repo.findByFactura_IdFactura(f.getIdFactura())) {
            if (ValeEntity.USADO.equals(previo.getEstado())) {
                limpiar(previo);
                previo.setEstado(ValeEntity.DISPONIBLE);
                repo.save(previo);
            }
        }
        List<String> codigos;
        try {
            codigos = expandirCodigos(f.getCupones());
        } catch (IllegalArgumentException e) {
            return 0;   // texto libre que no se puede interpretar: no es un error de la factura
        }
        if (codigos.isEmpty()) return 0;
        int n = 0;
        for (ValeEntity v : repo.findByCodigoIn(codigos)) {
            if (ValeEntity.ANULADO.equals(v.getEstado())) continue;
            if (ValeEntity.USADO.equals(v.getEstado()) && v.getFactura() != null
                    && !Objects.equals(v.getFactura().getIdFactura(), f.getIdFactura())) continue;
            v.setEstado(ValeEntity.USADO);
            v.setFactura(f);
            v.setFechaUso(f.getFechaEmision());
            if (v.getVehiculo() == null && v.getSitio() == null) {
                v.setVehiculo(f.getVehiculo());
                v.setSitio(f.getSitio());
            }
            repo.save(v);
            n++;
        }
        return n;
    }

    /** Devuelve a disponible los vales ligados a una factura (antes de eliminarla). Va en transaccion aparte para no frenar la baja. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void liberarDeFactura(Integer idFactura) {
        for (ValeEntity v : repo.findByFactura_IdFactura(idFactura)) {
            limpiar(v);
            v.setEstado(ValeEntity.DISPONIBLE);
            repo.save(v);
        }
    }

    // ------------------------------------------------------------------ DTO

    private static String vacioANulo(String t) {
        if (t == null) return null;
        String s = t.trim().replaceAll("\\s+", " ");
        return s.isEmpty() ? null : s;
    }

    ValeDTO aDTO(ValeEntity v) {
        ValeDTO d = new ValeDTO();
        d.setIdVale(v.getIdVale());
        d.setCodigo(v.getCodigo());
        d.setDenominacion(v.getDenominacion());
        d.setTipo(v.getTipo());
        d.setEstado(v.getEstado());
        if (v.getCompra() != null) {
            d.setIdCompra(v.getCompra().getIdCompra());
            d.setTrimestreCompra(v.getCompra().getTrimestre());
        }
        VehiculoEntity ve = v.getVehiculo();
        if (ve != null) {
            d.setIdVehiculo(ve.getIdVehiculo());
            d.setPlaca(ve.getPlaca());
        }
        SitioEntity si = v.getSitio();
        if (si != null) {
            d.setIdSitio(si.getIdSitio());
            d.setNombreSitio(si.getNombre());
        }
        if (v.getFactura() != null) {
            d.setIdFactura(v.getFactura().getIdFactura());
            d.setNumeroFactura(v.getFactura().getNumeroFactura());
        }
        d.setFechaAsignacion(v.getFechaAsignacion());
        d.setFechaUso(v.getFechaUso());
        d.setObservaciones(v.getObservaciones());
        d.setFechaRegistro(v.getFechaRegistro());
        return d;
    }

    CompraValesDTO aDTO(CompraValesEntity c) {
        CompraValesDTO d = new CompraValesDTO();
        d.setIdCompra(c.getIdCompra());
        d.setFechaCompra(c.getFechaCompra());
        d.setTrimestre(c.getTrimestre());
        d.setMonto(c.getMonto());
        d.setReferencia(c.getReferencia());
        d.setObservaciones(c.getObservaciones());
        if (c.getRegistradaPor() != null) d.setRegistradaPor(NotificacionService.nombreCompleto(c.getRegistradaPor()));
        d.setFechaRegistro(c.getFechaRegistro());
        return d;
    }
}
