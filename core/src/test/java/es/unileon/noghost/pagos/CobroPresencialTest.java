package es.unileon.noghost.pagos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class CobroPresencialTest {

    @Test
    void calculaElCambio() {
        assertEquals(new BigDecimal("5.00"), cobro("20.00").getCambio());
    }

    @Test
    void rechazaImporteRecibidoInsuficiente() {
        assertThrows(IllegalArgumentException.class, () -> cobro("14.99"));
    }

    private CobroPresencial cobro(String recibido) {
        return new CobroPresencial(1, new BigDecimal("15.00"), LocalDateTime.of(2026, 12, 25, 10, 0),
                "EFECTIVO", new BigDecimal(recibido));
    }
}
