package es.unileon.noghost.pagos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class PagoSimuladoTest {

    private final Clock reloj = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC);
    private final PagoSimulado pasarela = new PagoSimulado(reloj);
    private final MetodoPago tarjeta = new MetodoPago("tok_1", LocalDateTime.of(2026, 12, 1, 9, 0));

    @Test
    void aceptaCargosPorDefecto() {
        assertTrue(pasarela.isAceptarCargos());
        assertTrue(pasarela.cobrar(tarjeta, BigDecimal.TEN).isAceptado());
    }

    @Test
    void rechazaSiSeConfiguraParaNoAceptar() {
        assertFalse(new PagoSimulado(reloj, false).cobrar(tarjeta, BigDecimal.TEN).isAceptado());
        pasarela.setAceptarCargos(false);
        assertFalse(pasarela.cobrar(tarjeta, BigDecimal.TEN).isAceptado());
    }

    @Test
    void rechazaSinMetodoOConMetodoInvalidado() {
        assertFalse(pasarela.cobrar(null, BigDecimal.TEN).isAceptado());
        tarjeta.invalidar();
        assertFalse(pasarela.cobrar(tarjeta, BigDecimal.TEN).isAceptado());
    }

    @Test
    void numeraLasReferenciasYUsaElReloj() {
        CargoTarjeta primero = pasarela.cobrar(tarjeta, BigDecimal.TEN);
        CargoTarjeta segundo = pasarela.cobrar(tarjeta, BigDecimal.TEN);

        assertEquals("SIM-1", primero.getReferencia());
        assertEquals("SIM-2", segundo.getReferencia());
        assertEquals(LocalDateTime.of(2026, 12, 25, 10, 0), primero.getFechaHora());
    }

    @Test
    void devuelveSoloCargosAceptadosHastaSuImporte() {
        CargoTarjeta aceptado = pasarela.cobrar(tarjeta, BigDecimal.TEN);
        CargoTarjeta rechazado = pasarela.cobrar(null, BigDecimal.TEN);

        assertTrue(pasarela.devolver(aceptado, new BigDecimal("10.00")));
        assertFalse(pasarela.devolver(aceptado, new BigDecimal("10.01")));
        assertFalse(pasarela.devolver(rechazado, BigDecimal.ONE));
    }

    @Test
    void rechazaImporteNuloONegativo() {
        assertThrows(IllegalArgumentException.class, () -> pasarela.cobrar(tarjeta, null));
        assertThrows(IllegalArgumentException.class, () -> pasarela.cobrar(tarjeta, new BigDecimal("-1")));
    }
}
