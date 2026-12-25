package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class CitasDeEjemploTest {

    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2026-12-23T12:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate LUNES = LocalDate.of(2026, 12, 21);
    private static final LocalDate DOMINGO = LUNES.plusDays(6);

    @Test
    void conClockFijoSonDeterministasYEstanEnElRango() {
        List<CitaAgenda> semana = new CitasDeEjemplo(RELOJ).citasEntre(LUNES, DOMINGO);

        assertEquals(semana, new CitasDeEjemplo(RELOJ).citasEntre(LUNES, DOMINGO));
        assertTrue(semana.size() >= 12 && semana.size() <= 15);
        assertTrue(semana.stream().allMatch(c -> !c.dia().isBefore(LUNES)
                && c.dia().isBefore(DOMINGO)
                && !c.inicio().toLocalTime().isBefore(LocalTime.of(9, 0))
                && !c.fin().toLocalTime().isAfter(LocalTime.of(20, 0))));

        List<CitaAgenda> jueves =
                new CitasDeEjemplo(RELOJ).citasEntre(LUNES.plusDays(3), LUNES.plusDays(3));
        assertFalse(jueves.isEmpty());
        assertTrue(jueves.stream().allMatch(c -> c.dia().equals(LUNES.plusDays(3))));
        assertTrue(new CitasDeEjemplo(RELOJ)
                .citasEntre(LUNES.plusWeeks(1), DOMINGO.plusWeeks(1)).isEmpty());
    }

    @Test
    void estanLosCincoEstados() {
        assertEquals(EnumSet.allOf(CitaAgenda.Estado.class),
                new CitasDeEjemplo(RELOJ).citasEntre(LUNES, DOMINGO).stream()
                        .map(CitaAgenda::estado)
                        .collect(Collectors.toSet()));
    }
}
