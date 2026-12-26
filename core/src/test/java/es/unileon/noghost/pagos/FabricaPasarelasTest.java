package es.unileon.noghost.pagos;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.ModoPago;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class FabricaPasarelasTest {

    private final FabricaPasarelas fabrica = new FabricaPasarelas(
            Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC));

    @Test
    void fabricaCreaPagoDesactivadoEnModoOff() {
        assertInstanceOf(PagoDesactivado.class, fabrica.crearPasarela(ModoPago.OFF));
    }

    @Test
    void fabricaCreaPagoSimuladoEnModoMock() {
        assertInstanceOf(PagoSimulado.class, fabrica.crearPasarela(ModoPago.MOCK));
    }

    @Test
    void fabricaRechazaModoNulo() {
        assertThrows(IllegalArgumentException.class, () -> fabrica.crearPasarela(null));
    }

    @Test
    void fabricaRechazaModoRealEnNivel1() {
        UnsupportedOperationException error = assertThrows(UnsupportedOperationException.class,
                () -> fabrica.crearPasarela(ModoPago.REAL));

        assertTrue(error.getMessage().contains("Nivel 3"));
    }

    @Test
    void cadaLlamadaCreaUnaPasarelaNueva() {
        assertNotSame(fabrica.crearPasarela(ModoPago.MOCK), fabrica.crearPasarela(ModoPago.MOCK));
    }

    @Test
    void modoOffPorDefectoNuncaCobra() {
        PasarelaPago pasarela = fabrica.crearPasarela(ModoPago.desdeTexto(null));

        assertFalse(pasarela.cobrar(null, BigDecimal.TEN).isAceptado());
    }
}
