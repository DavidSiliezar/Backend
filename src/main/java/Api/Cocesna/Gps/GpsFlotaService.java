package Api.Cocesna.Gps;

import Api.Cocesna.Tipo.Entity.TipoEntity;
import Api.Cocesna.Tipo.Repository.TipoRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** La flota del GPS frente a los vehiculos registrados: el mapa muestra solo los registrados y se pueden registrar los que faltan. */
@Slf4j
@Service
@Transactional(readOnly = true)
public class GpsFlotaService {

    private final GpsClient cliente;
    private final VehiculoRepository vehiculoRepo;
    private final TipoRepository tipoRepo;

    public GpsFlotaService(GpsClient cliente, VehiculoRepository vehiculoRepo, TipoRepository tipoRepo) {
        this.cliente = cliente;
        this.vehiculoRepo = vehiculoRepo;
        this.tipoRepo = tipoRepo;
    }

    private Map<String, String> registradas() {
        return GpsFlotaFiltro.registradas(vehiculoRepo.findAll().stream().map(VehiculoEntity::getPlaca).toList());
    }

    /** Dispositivos del GPS que son vehiculos registrados (para el mapa). */
    public JsonNode dispositivosRegistrados() {
        return GpsFlotaFiltro.filtrar(cliente.obtenerDispositivos(), registradas());
    }

    /** Matriculas que aparecen en el GPS y todavia no estan registradas. */
    public List<String> pendientes() {
        return GpsFlotaFiltro.sinRegistrar(cliente.obtenerDispositivos(), registradas());
    }

    /**
     * Registra los vehiculos del GPS que faltan, con datos provisionales (hay que completarlos en Vehiculos): ano actual,
     * 0 km, VIN "SINVIN..." (unico por matricula) y el primer tipo del catalogo. Devuelve las matriculas creadas.
     */
    @Transactional
    public List<String> importar() {
        List<String> faltantes = pendientes();
        if (faltantes.isEmpty()) return List.of();
        TipoEntity tipo = tipoRepo.findAll().stream().min(Comparator.comparing(TipoEntity::getIdTipo))
                .orElseThrow(() -> new IllegalStateException("No hay tipos de vehículo en el catálogo. Registra un vehículo manualmente primero."));
        List<String> creadas = new ArrayList<>();
        for (String placa : faltantes) {
            VehiculoEntity v = new VehiculoEntity();
            v.setPlaca(placa);
            v.setAnio(LocalDate.now().getYear());
            v.setKilometraje(0.0);
            v.setNumerovin("SINVIN00" + placa.replaceAll("\\D", ""));
            v.setAseguradora("ACSA");
            v.setEstado("Operativo");
            v.setTipo(tipo);
            vehiculoRepo.save(v);
            creadas.add(placa);
        }
        log.info("Vehiculos registrados desde el GPS: {}", creadas);
        return creadas;
    }
}
