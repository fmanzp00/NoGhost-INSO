package es.unileon.noghost.antighosting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class BloqueoTest {

    @Test
    void bloqueoTemporalEstaVigenteHastaFechaFinYLuegoVencido() {
        LocalDateTime inicio = LocalDateTime.of(2027, 1, 1, 10, 0);
        LocalDateTime fin = LocalDateTime.of(2027, 1, 15, 10, 0);
        Bloqueo bloqueo = Bloqueo.nuevo(3L, "Inasistencias reiteradas", inicio, fin);

        assertTrue(bloqueo.estaVigente(LocalDateTime.of(2027, 1, 10, 9, 0)));
        assertFalse(bloqueo.estaVencido(LocalDateTime.of(2027, 1, 10, 9, 0)));

        assertFalse(bloqueo.estaVigente(fin));
        assertTrue(bloqueo.estaVencido(fin));

        bloqueo.levantar(fin);
        assertFalse(bloqueo.isActivo());
        assertFalse(bloqueo.estaVencido(fin));
        assertEquals(fin, bloqueo.getFechaLevantamiento());
    }

    @Test
    void bloqueoIndefinidoNuncaVenceSoloSeLevantaManualmente() {
        LocalDateTime inicio = LocalDateTime.of(2027, 1, 1, 10, 0);
        Bloqueo bloqueo = Bloqueo.nuevo(3L, "Incidencia grave", inicio, null);

        assertTrue(bloqueo.estaVigente(inicio.plusYears(5)));
        assertFalse(bloqueo.estaVencido(inicio.plusYears(5)));
    }

    @Test
    void rechazaFechaFinAnteriorOIgualAlInicio() {
        LocalDateTime inicio = LocalDateTime.of(2027, 1, 10, 10, 0);
        assertThrows(IllegalArgumentException.class,
                () -> Bloqueo.nuevo(3L, "Motivo", inicio, inicio));
    }
}
