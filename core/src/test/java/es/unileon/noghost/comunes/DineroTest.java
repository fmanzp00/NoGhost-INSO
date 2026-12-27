package es.unileon.noghost.comunes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class DineroTest {

    @Test
    void normalizaDosDecimalesYRedondeaHalfUp() {
        assertEquals(Dinero.euros("15"), Dinero.euros("15.00"));
        assertEquals(Dinero.euros("15").hashCode(), Dinero.euros("15.00").hashCode());
        assertEquals(Dinero.euros("10.01"), Dinero.euros("10.005"));
        assertEquals(Dinero.euros("10.00"), Dinero.euros("10.004"));
    }

    @Test
    void sumaYRestaSinPerderCentimos() {
        Dinero resultado = Dinero.euros("0.10").sumar(Dinero.euros("0.20"));
        assertEquals(Dinero.euros("0.30"), resultado);

        Dinero cambio = Dinero.euros(20).restar(Dinero.euros("15.50"));
        assertEquals(Dinero.euros("4.50"), cambio);
    }

    @Test
    void permiteDescuadreNegativoYCompruebaSignos() {
        Dinero descuadre = Dinero.euros(95).restar(Dinero.euros(100));
        assertEquals(Dinero.euros("-5.00"), descuadre);
        assertTrue(descuadre.esNegativo());
        assertFalse(descuadre.esPositivo());
        assertTrue(Dinero.CERO.esCero());
        assertTrue(Dinero.euros("0.01").esPositivo());
    }

    @Test
    void comparaImportesYFormateaEnEuros() {
        assertTrue(Dinero.euros("15.50").compareTo(Dinero.euros(15)) > 0);
        assertEquals(0, Dinero.euros(10).compareTo(Dinero.euros("10.00")));
        assertEquals("15,50 €", Dinero.euros("15.5").toString());
        assertEquals("10,00 USD", new Dinero(BigDecimal.TEN, "usd").toString());
    }

    @Test
    void rechazaValoresNulosInvalidosOMonedasDistintas() {
        assertThrows(IllegalArgumentException.class, () -> Dinero.euros((BigDecimal) null));
        assertThrows(IllegalArgumentException.class, () -> Dinero.euros(" "));
        assertThrows(IllegalArgumentException.class, () -> Dinero.euros("abc"));
        assertThrows(IllegalArgumentException.class, () -> new Dinero(BigDecimal.ONE, " "));
        assertThrows(IllegalArgumentException.class, () -> Dinero.CERO.sumar(null));

        Dinero dolares = new Dinero(BigDecimal.TEN, "USD");
        assertThrows(IllegalArgumentException.class, () -> Dinero.euros(10).sumar(dolares));
        assertThrows(IllegalArgumentException.class, () -> Dinero.euros(10).restar(dolares));
        assertThrows(IllegalArgumentException.class, () -> Dinero.euros(10).compareTo(dolares));
    }
}
