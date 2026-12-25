package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ModoAgendaTest {

    private static final LocalDate MIERCOLES = LocalDate.of(2026, 12, 23);

    @Test
    void semanaVaDeLunesADomingo() {
        assertEquals(LocalDate.of(2026, 12, 21), ModoAgenda.SEMANA.desde(MIERCOLES));
        assertEquals(LocalDate.of(2026, 12, 27), ModoAgenda.SEMANA.hasta(MIERCOLES));
    }

    @Test
    void diaEsElMismo() {
        assertEquals(MIERCOLES, ModoAgenda.DIA.desde(MIERCOLES));
        assertEquals(MIERCOLES, ModoAgenda.DIA.hasta(MIERCOLES));
    }

    @Test
    void desplazarSemanaYDia() {
        assertEquals(LocalDate.of(2026, 12, 30), ModoAgenda.SEMANA.desplazar(MIERCOLES, 1));
        assertEquals(LocalDate.of(2026, 12, 16), ModoAgenda.SEMANA.desplazar(MIERCOLES, -1));
        assertEquals(LocalDate.of(2026, 12, 24), ModoAgenda.DIA.desplazar(MIERCOLES, 1));
        assertEquals(LocalDate.of(2026, 12, 22), ModoAgenda.DIA.desplazar(MIERCOLES, -1));
    }
}
