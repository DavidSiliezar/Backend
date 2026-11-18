package Api.Cocesna.Factura;

import Api.Cocesna.Usuario.InterfacesWeb;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PermisoFacturasTest {

    @Test
    @DisplayName("El administrador con acceso total ve Facturas y reportes; el tecnico nunca")
    void soloAdministrador() {
        assertTrue(InterfacesWeb.efectivas("Administrador", null).contains("facturas"));
        assertFalse(InterfacesWeb.efectivas("Técnico de Mantenimiento", null).contains("facturas"));
        assertFalse(InterfacesWeb.efectivas("Técnico de Mantenimiento", "inicio,facturas").contains("facturas"));
    }

    @Test
    @DisplayName("Un administrador restringido solo la ve si se la dejaron")
    void adminRestringido() {
        assertFalse(InterfacesWeb.efectivas("Administrador", "inicio,vehiculos").contains("facturas"));
        assertTrue(InterfacesWeb.efectivas("Administrador", "inicio,facturas").contains("facturas"));
        assertTrue(InterfacesWeb.validarAdministrador(List.of("inicio", "facturas")).contains("facturas"));
    }
}
