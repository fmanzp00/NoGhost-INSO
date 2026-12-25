package es.unileon.noghost.pagos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.antighosting.Penalizacion;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class ServicioCobrosFalsoTest {

    private final ServicioCobrosFalso cobros = new ServicioCobrosFalso(
            Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC));
    private final Cliente cliente = new Cliente(1);
    private final Cita cita = new Cita(10, cliente, new BigDecimal("15.00"));

    @Test
    void dejaLaPenalizacionPendienteComoDeuda() {
        Penalizacion p = penalizacion(cita);
        p.marcarCargada();

        cobros.cobrarPenalizacion(p);
        cobros.cobrarPenalizacion(p);

        assertFalse(p.estaCobrada());
        assertEquals(new BigDecimal("5.00"), cobros.deudaDe(cliente));
        assertEquals(1, cobros.getPenalizaciones().size());
    }

    @Test
    void sumaSoloLaDeudaDelCliente() {
        cobros.cobrarPenalizacion(penalizacion(cita));
        cobros.cobrarPenalizacion(penalizacion(new Cita(11, new Cliente(2), BigDecimal.TEN)));

        assertEquals(new BigDecimal("5.00"), cobros.deudaDe(cliente));
    }

    @Test
    void sinPenalizacionesNoHayDeuda() {
        assertEquals(0, cobros.deudaDe(cliente).signum());
    }

    @Test
    void cobraCitaMasDeudaYSaldaLasPenalizaciones() {
        Penalizacion p = penalizacion(cita);
        cobros.cobrarPenalizacion(p);

        CobroPresencial cobro = cobros.registrarCobroPresencial(
                cliente, cita, new BigDecimal("50.00"), new Empleado(1));

        assertEquals(new BigDecimal("20.00"), cobro.getImporte());
        assertEquals(new BigDecimal("30.00"), cobro.getCambio());
        assertTrue(p.estaCobrada());
        assertEquals(0, cobros.deudaDe(cliente).signum());
    }

    @Test
    void rechazaImporteRecibidoQueNoCubreLaDeuda() {
        Penalizacion p = penalizacion(cita);
        cobros.cobrarPenalizacion(p);

        assertThrows(IllegalArgumentException.class, () -> cobros.registrarCobroPresencial(
                cliente, cita, new BigDecimal("15.00"), new Empleado(1)));
        assertFalse(p.estaCobrada());
    }

    @Test
    void rechazaDatosNulos() {
        assertThrows(IllegalArgumentException.class, () -> cobros.cobrarPenalizacion(null));
        assertThrows(IllegalArgumentException.class, () -> cobros.deudaDe(null));
        assertThrows(IllegalArgumentException.class,
                () -> cobros.registrarCobroPresencial(cliente, cita, BigDecimal.TEN, null));
    }

    private Penalizacion penalizacion(Cita deCita) {
        return new Penalizacion(1, deCita, new BigDecimal("5.00"));
    }
}
