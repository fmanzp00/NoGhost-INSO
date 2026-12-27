package es.unileon.noghost.comunes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ModoPagoTest {

    @Test
    void usaOffPorDefecto() {
        assertEquals(ModoPago.OFF, ModoPago.desdeTexto(null));
        assertEquals(ModoPago.OFF, ModoPago.desdeTexto("   "));
    }

    @Test
    void leeLosModosSinDistinguirMayusculas() {
        assertEquals(ModoPago.OFF, ModoPago.desdeTexto("OFF"));
        assertEquals(ModoPago.MOCK, ModoPago.desdeTexto(" Mock "));
        assertEquals(ModoPago.REAL, ModoPago.desdeTexto("real"));
    }

    @Test
    void rechazaValorDesconocido() {
        assertThrows(IllegalArgumentException.class, () -> ModoPago.desdeTexto("si"));
    }
}
