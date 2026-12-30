package es.unileon.noghost.pagos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class PagoDesactivadoTest {

    private final PagoDesactivado pasarela = new PagoDesactivado(
            Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC));
    private final MetodoPago tarjeta = new MetodoPago("tok_1", LocalDateTime.of(2026, 12, 1, 9, 0));

    @Test
    void nuncaAceptaUnCargo() {
        assertFalse(pasarela.cobrar(tarjeta, BigDecimal.TEN).isAceptado());
        assertFalse(pasarela.cobrar(null, BigDecimal.TEN).isAceptado());
    }

    @Test
    void noAportaNadaACaja() {
        assertEquals(0, pasarela.cobrar(tarjeta, BigDecimal.TEN).aportacionACaja().signum());
    }

    @Test
    void nuncaDevuelve() {
        CargoTarjeta cargo = pasarela.cobrar(tarjeta, BigDecimal.TEN);

        assertFalse(pasarela.devolver(cargo, BigDecimal.ONE));
    }

    @Test
    void rechazaImporteNuloCeroONegativo() {
        assertThrows(IllegalArgumentException.class, () -> pasarela.cobrar(tarjeta, null));
        assertThrows(IllegalArgumentException.class, () -> pasarela.cobrar(tarjeta, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> pasarela.cobrar(tarjeta, new BigDecimal("-1")));
    }
}
