package es.unileon.noghost.pagos;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class CargoTarjetaTest {

    @Test
    void rechazaCargoAceptadoSinMetodo() {
        assertThrows(IllegalArgumentException.class, () -> new CargoTarjeta(
                1, BigDecimal.TEN, LocalDateTime.of(2026, 12, 25, 10, 0), null, "REF", true));
    }
}
