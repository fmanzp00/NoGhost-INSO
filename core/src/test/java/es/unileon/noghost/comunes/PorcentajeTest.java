package es.unileon.noghost.comunes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PorcentajeTest {

    @Test
    void normalizaEscalaYFormateaSinNotacionCientifica() {
        assertEquals(Porcentaje.de(50), Porcentaje.de("50.00"));
        assertEquals(Porcentaje.de(50).hashCode(), Porcentaje.de("50.00").hashCode());
        assertEquals(Porcentaje.CERO, Porcentaje.de("0.00"));
        assertEquals("50 %", Porcentaje.de("50.00").toString());
        assertEquals("12,5 %", Porcentaje.de("12.50").toString());
    }

    @Test
    void calculaPorcentajesAntiGhostingYRedondeaHalfUp() {
        Dinero base = Dinero.euros(20);
        assertEquals(Dinero.CERO, Porcentaje.CERO.de(base));
        assertEquals(Dinero.euros(10), Porcentaje.de(50).de(base));
        assertEquals(Dinero.euros(15), Porcentaje.de(75).de(base));
        assertEquals(base, Porcentaje.CIEN.de(base));

        Dinero impar = Dinero.euros("15.55");
        assertEquals(Dinero.euros("7.78"), Porcentaje.de(50).de(impar));
        assertEquals(Dinero.euros("11.66"), impar.por(Porcentaje.de(75)));
    }

    @Test
    void comparaPorcentajesYRechazaValoresFueraDeRangoONulos() {
        assertTrue(Porcentaje.de(75).compareTo(Porcentaje.de(50)) > 0);

        assertThrows(IllegalArgumentException.class, () -> new Porcentaje(null));
        assertThrows(IllegalArgumentException.class, () -> Porcentaje.de(" "));
        assertThrows(IllegalArgumentException.class, () -> Porcentaje.de("abc"));
        assertThrows(IllegalArgumentException.class, () -> Porcentaje.de(-1));
        assertThrows(IllegalArgumentException.class, () -> Porcentaje.de("100.01"));
        assertThrows(IllegalArgumentException.class, () -> Porcentaje.de(50).de((Dinero) null));
        assertThrows(IllegalArgumentException.class, () -> Dinero.euros(10).por(null));
    }
}
