package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.usuarios.Cliente;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class ControladorCitasFalsoTest {

    private final Cliente cliente = new Cliente(1);
    private final Cita propia = new Cita(10, cliente, BigDecimal.TEN);
    private final Cita ajena = new Cita(11, new Cliente(2), BigDecimal.TEN);
    private final ControladorCitasFalso control = new ControladorCitasFalso(List.of(propia, ajena));

    @Test
    void muestraSoloLasPendientesDelCliente() {
        assertEquals(List.of(propia), control.verCitasPendientes(cliente));
    }

    @Test
    void rechazaSeleccionarUnaCitaInexistente() {
        assertThrows(IllegalArgumentException.class, () -> control.seleccionarCita(99));
    }

    @Test
    void rechazaCancelarSinSeleccion() {
        assertThrows(IllegalStateException.class, control::confirmarCancelacion);
    }

    @Test
    void cancelaLaCitaSeleccionada() {
        control.seleccionarCita(10);

        control.confirmarCancelacion();

        assertEquals(List.of(), control.verCitasPendientes(cliente));
        assertEquals(List.of(propia), control.getCanceladas());
    }
}
