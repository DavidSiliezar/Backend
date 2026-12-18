package Api.Cocesna.Usuario;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InicialesAeronauticasTest {

    @Test
    void generaConPrimerNombreYPrimerApellido() {
        assertEquals("Foxtrot Romeo", InicialesAeronauticas.generar("Francisco José", "Romero López"));
        assertEquals("Delta Sierra", InicialesAeronauticas.generar("David", "Siliezar"));
        assertEquals("Echo November", InicialesAeronauticas.generar("Élmer", "Ñamendi"));
        assertEquals("Juliett X-ray", InicialesAeronauticas.generar(" juan ", "xicay"));
        assertEquals("Alfa", InicialesAeronauticas.generar("Ana", ""));
        assertEquals("Sin iniciales", InicialesAeronauticas.generar(null, "  "));
    }

    @Test
    void limpiaLoEscritoAMano() {
        assertEquals("Foxtrot Romeo", InicialesAeronauticas.limpiar("  Foxtrot   Romeo "));
        assertEquals("Pancho", InicialesAeronauticas.limpiar("Pancho"));
        assertNull(InicialesAeronauticas.limpiar("   "));
        assertNull(InicialesAeronauticas.limpiar("FR2026"));
        assertThrows(IllegalArgumentException.class, () -> InicialesAeronauticas.limpiar("<b>x</b>"));
        assertThrows(IllegalArgumentException.class, () -> InicialesAeronauticas.limpiar("a".repeat(41)));
    }

    @Test
    void reconoceCarnetsViejos() {
        assertTrue(InicialesAeronauticas.esCarnetViejo("DS202612345"));
        assertTrue(InicialesAeronauticas.esCarnetViejo(null));
        assertFalse(InicialesAeronauticas.esCarnetViejo("Delta Sierra"));
        assertFalse(InicialesAeronauticas.esCarnetViejo("Pancho"));
    }
}
