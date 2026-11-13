package Api.Cocesna.Gps;

import Api.Cocesna.Tipo.Entity.TipoEntity;
import Api.Cocesna.Tipo.Repository.TipoRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GpsFlotaServiceTest {

    private GpsClient cliente;
    private VehiculoRepository vehiculoRepo;
    private TipoRepository tipoRepo;
    private GpsFlotaService servicio;

    private static final String GPS = """
            [{"id":1,"title":"Flota","items":[
                {"id":10,"name":"MI-1079","lat":13.7,"lng":-89.1},
                {"id":11,"name":"MI-1212","lat":13.8,"lng":-89.2},
                {"id":12,"name":"mi 1510 Hilux","lat":13.5,"lng":-88.9},
                {"id":13,"name":"MI-1212","lat":13.8,"lng":-89.2},
                {"id":14,"name":"Camión ajeno","lat":1,"lng":1}]}]""";

    private static VehiculoEntity vehiculo(String placa) {
        VehiculoEntity v = new VehiculoEntity();
        v.setPlaca(placa);
        return v;
    }

    @BeforeEach
    void preparar() {
        cliente = mock(GpsClient.class);
        vehiculoRepo = mock(VehiculoRepository.class);
        tipoRepo = mock(TipoRepository.class);
        servicio = new GpsFlotaService(cliente, vehiculoRepo, tipoRepo);
        JsonNode datos = new ObjectMapper().readTree(GPS);
        when(cliente.obtenerDispositivos()).thenReturn(datos);
        when(vehiculoRepo.findAll()).thenReturn(List.of(vehiculo("MI-1079")));
    }

    @Test
    @DisplayName("Las pendientes son las matrículas MI del GPS que no están registradas, sin repetir")
    void pendientes() {
        assertEquals(List.of("MI-1212", "MI-1510"), servicio.pendientes());
    }

    @Test
    @DisplayName("El mapa solo recibe los vehículos registrados")
    void mapaSoloRegistrados() {
        JsonNode r = servicio.dispositivosRegistrados();
        assertEquals(1, r.get(0).get("items").size());
        assertEquals("MI-1079", r.get(0).get("items").get(0).get("name").asText());
    }

    @Test
    @DisplayName("Importar registra los que faltan con datos provisionales y no repite los ya registrados")
    void importar() {
        TipoEntity tipo = new TipoEntity();
        tipo.setIdTipo(2);
        when(tipoRepo.findAll()).thenReturn(List.of(tipo));

        List<String> creadas = servicio.importar();

        assertEquals(List.of("MI-1212", "MI-1510"), creadas);
        ArgumentCaptor<VehiculoEntity> guardado = ArgumentCaptor.forClass(VehiculoEntity.class);
        verify(vehiculoRepo, times(2)).save(guardado.capture());
        VehiculoEntity primero = guardado.getAllValues().get(0);
        assertEquals("MI-1212", primero.getPlaca());
        assertEquals("SINVIN001212", primero.getNumerovin(), "VIN provisional único por matrícula");
        assertTrue(primero.getNumerovin().matches("[A-Za-z0-9]{11,17}"), "cumple el formato de VIN del sistema");
        assertEquals(0.0, primero.getKilometraje());
        assertEquals("Operativo", primero.getEstado());
        assertEquals("ACSA", primero.getAseguradora());
        assertSame(tipo, primero.getTipo());
    }

    @Test
    @DisplayName("Sin pendientes no se crea nada, y sin tipos en el catálogo se avisa")
    void casosBorde() {
        when(vehiculoRepo.findAll()).thenReturn(List.of(vehiculo("MI-1079"), vehiculo("MI-1212"), vehiculo("MI-1510")));
        assertTrue(servicio.importar().isEmpty());
        verify(vehiculoRepo, never()).save(any());

        when(vehiculoRepo.findAll()).thenReturn(List.of(vehiculo("MI-1079")));
        when(tipoRepo.findAll()).thenReturn(List.of());
        assertThrows(IllegalStateException.class, () -> servicio.importar());
    }
}
