package es.unileon.noghost.comunes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class FranjaHorariaTest {

    private static final LocalDate DIA = LocalDate.of(2026, 12, 28);

    @Test
    void detectaSolapesYPermiteFranjasContiguas() {
        FranjaHoraria primera = FranjaHoraria.de(DIA, LocalTime.of(10, 0), LocalTime.of(10, 30));
        FranjaHoraria contigua = FranjaHoraria.de(DIA, LocalTime.of(10, 30), LocalTime.of(11, 0));
        FranjaHoraria cruzada = FranjaHoraria.de(DIA, LocalTime.of(10, 15), LocalTime.of(10, 45));
        FranjaHoraria contenida = FranjaHoraria.desdeDuracion(LocalDateTime.of(DIA, LocalTime.of(10, 5)), 15);

        assertFalse(primera.seSolapaCon(contigua));
        assertFalse(contigua.seSolapaCon(primera));
        assertTrue(primera.seSolapaCon(cruzada));
        assertTrue(primera.seSolapaCon(contenida));
        assertTrue(primera.seSolapaCon(primera));
    }

    @Test
    void calculaHorasRestantesParaReglaDe24HorasECitaEmpezada() {
        FranjaHoraria franja = FranjaHoraria.de(DIA, LocalTime.of(12, 0), LocalTime.of(12, 45));

        assertEquals(25L, franja.horasDesde(LocalDateTime.of(2026, 12, 27, 11, 0)));
        assertEquals(24L, franja.horasDesde(LocalDateTime.of(2026, 12, 27, 12, 0)));
        assertEquals(23L, franja.horasDesde(LocalDateTime.of(2026, 12, 27, 12, 0, 1)));
        assertEquals(0L, franja.horasDesde(LocalDateTime.of(2026, 12, 28, 11, 30)));
        assertEquals(0L, franja.horasDesde(LocalDateTime.of(2026, 12, 28, 12, 0)));
        assertEquals(-1L, franja.horasDesde(LocalDateTime.of(2026, 12, 28, 12, 1)));
    }

    @Test
    void trasladaAFechaConservandoHorarioYDuracion() {
        FranjaHoraria original = FranjaHoraria.de(DIA, LocalTime.of(16, 0), LocalTime.of(16, 45));
        LocalDate semanaSiguiente = DIA.plusWeeks(1);
        FranjaHoraria trasladada = original.enFecha(semanaSiguiente);

        assertEquals(semanaSiguiente, trasladada.fecha());
        assertEquals(LocalTime.of(16, 0), trasladada.horaInicio());
        assertEquals(LocalTime.of(16, 45), trasladada.horaFin());
        assertEquals(45, trasladada.duracionMinutos());
        assertTrue(original.compareTo(trasladada) < 0);
    }

    @Test
    void rechazaFranjasInvertidasVaciasNulasOQueCruzanMedianoche() {
        assertThrows(IllegalArgumentException.class, () -> new FranjaHoraria(null, LocalDateTime.now()));
        assertThrows(IllegalArgumentException.class,
                () -> FranjaHoraria.de(DIA, LocalTime.of(10, 0), LocalTime.of(10, 0)));
        assertThrows(IllegalArgumentException.class,
                () -> FranjaHoraria.de(DIA, LocalTime.of(11, 0), LocalTime.of(10, 0)));
        assertThrows(IllegalArgumentException.class,
                () -> new FranjaHoraria(
                        LocalDateTime.of(DIA, LocalTime.of(23, 30)),
                        LocalDateTime.of(DIA.plusDays(1), LocalTime.of(0, 15))));
        assertThrows(IllegalArgumentException.class,
                () -> FranjaHoraria.desdeDuracion(LocalDateTime.of(DIA, LocalTime.of(10, 0)), 0));
    }
}
