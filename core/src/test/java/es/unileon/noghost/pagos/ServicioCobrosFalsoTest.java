package es.unileon.noghost.pagos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.antighosting.Penalizacion;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ServicioCobrosFalsoTest {

    private final ServicioCobrosFalso cobros = new ServicioCobrosFalso(
            Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC));

    @BeforeEach
    void anadeLaCita() {
        cobros.anadirCita(10, new BigDecimal("15.00"));
    }

    @Test
    void dejaLaPenalizacionPendienteComoDeuda() {
        Penalizacion p = penalizacion(1);
        p.marcarCargada();

        cobros.cobrarPenalizacion(p);
        cobros.cobrarPenalizacion(p);

        assertFalse(p.estaCobrada());
        assertEquals(new BigDecimal("5.00"), cobros.deudaDe(1));
        assertEquals(1, cobros.getPenalizaciones().size());
    }

    @Test
    void sumaSoloLaDeudaDelCliente() {
        cobros.cobrarPenalizacion(penalizacion(1));
        cobros.cobrarPenalizacion(penalizacion(2));

        assertEquals(new BigDecimal("5.00"), cobros.deudaDe(1));
    }

    @Test
    void sinPenalizacionesNoHayDeuda() {
        assertEquals(0, cobros.deudaDe(1).signum());
    }

    @Test
    void cobraCitaMasDeudaYSaldaLasPenalizaciones() {
        Penalizacion p = penalizacion(1);
        cobros.cobrarPenalizacion(p);

        CobroPresencial cobro = cobros.registrarCobroPresencial(
                1, 10, new BigDecimal("50.00"), 1);

        assertEquals(new BigDecimal("20.00"), cobro.getImporte());
        assertEquals(new BigDecimal("30.00"), cobro.getCambio());
        assertTrue(p.estaCobrada());
        assertEquals(0, cobros.deudaDe(1).signum());
    }

    @Test
    void rechazaImporteRecibidoQueNoCubreLaDeuda() {
        Penalizacion p = penalizacion(1);
        cobros.cobrarPenalizacion(p);

        assertThrows(IllegalArgumentException.class, () -> cobros.registrarCobroPresencial(
                1, 10, new BigDecimal("15.00"), 1));
        assertFalse(p.estaCobrada());
    }

    @Test
    void rechazaDatosNulos() {
        assertThrows(IllegalArgumentException.class, () -> cobros.cobrarPenalizacion(null));
        assertThrows(IllegalArgumentException.class,
                () -> cobros.registrarCobroPresencial(1, 10, null, 1));
    }

    @Test
    void rechazaCobrarUnaCitaNoAnadida() {
        assertThrows(IllegalArgumentException.class,
                () -> cobros.registrarCobroPresencial(1, 99, BigDecimal.TEN, 1));
    }

    private Penalizacion penalizacion(long idCliente) {
        return new Penalizacion(idCliente, 10, idCliente, new BigDecimal("5.00"));
    }
}
