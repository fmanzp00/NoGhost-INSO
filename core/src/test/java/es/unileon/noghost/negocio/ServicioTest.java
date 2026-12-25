package es.unileon.noghost.negocio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ServicioTest {

    @Test
    void creaServicioValido() {
        Servicio corte = new Servicio(1, "  Corte de pelo ", 30, new BigDecimal("15.00"), true);

        assertEquals("Corte de pelo", corte.nombre());
        assertEquals(30, corte.duracionMin());
        assertEquals(new BigDecimal("15.00"), corte.precio());
    }

    @Test
    void descripcionNulaQuedaVacia() {
        Servicio corte = new Servicio(1, "Corte", null, 30, BigDecimal.TEN, true);

        assertEquals("", corte.descripcion());
    }

    @Test
    void admitePrecioCero() {
        Servicio gratis = new Servicio(2, "Consulta", 10, BigDecimal.ZERO, true);

        assertEquals(0, gratis.precio().signum());
    }

    @Test
    void rechazaNombreVacio() {
        assertThrows(IllegalArgumentException.class,
                () -> new Servicio(1, "   ", 30, BigDecimal.TEN, true));
    }

    @Test
    void rechazaDuracionNoPositiva() {
        assertThrows(IllegalArgumentException.class,
                () -> new Servicio(1, "Corte", 0, BigDecimal.TEN, true));
    }

    @Test
    void rechazaPrecioNegativo() {
        assertThrows(IllegalArgumentException.class,
                () -> new Servicio(1, "Corte", 30, new BigDecimal("-0.01"), true));
    }
}
