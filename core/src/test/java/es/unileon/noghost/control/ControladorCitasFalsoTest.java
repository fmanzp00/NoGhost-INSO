package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class ControladorCitasFalsoTest {

    private static final LocalDateTime INICIO = LocalDateTime.of(2026, 12, 28, 10, 0);

    private final CitaPendiente propia = new CitaPendiente(10, 1, INICIO, "Corte", BigDecimal.TEN);
    private final CitaPendiente ajena = new CitaPendiente(11, 2, INICIO, "Tinte", BigDecimal.TEN);
    private final ControladorCitasFalso control = new ControladorCitasFalso(List.of(propia, ajena));

    @Test
    void muestraSoloLasPendientesDelCliente() {
        assertEquals(List.of(propia), control.verCitasPendientes(1));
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

        assertEquals(List.of(), control.verCitasPendientes(1));
        assertEquals(List.of(propia), control.getCanceladas());
    }

    @Test
    void rechazaCitaPendienteSinServicioOConPrecioNegativo() {
        assertThrows(IllegalArgumentException.class,
                () -> new CitaPendiente(12, 1, INICIO, "  ", BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class,
                () -> new CitaPendiente(12, 1, INICIO, "Corte", new BigDecimal("-1")));
    }
}
