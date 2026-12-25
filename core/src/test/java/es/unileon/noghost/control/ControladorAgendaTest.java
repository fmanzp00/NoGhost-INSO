package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class ControladorAgendaTest {

    private static final LocalDate LUNES = LocalDate.of(2026, 12, 21);
    private static final LocalDate DOMINGO = LUNES.plusDays(6);

    private static CitaAgenda cita(long id, LocalDateTime inicio) {
        return new CitaAgenda(id, inicio, inicio.plusMinutes(30), "Corte de pelo", "Cliente 1",
                "Ana", CitaAgenda.Estado.PENDIENTE);
    }

    private final ControladorAgenda sinCitas = new ControladorAgenda((desde, hasta) -> List.of());

    @Test
    void devuelveLasCitasDelRangoOrdenadas() {
        CitaAgenda tarde = cita(1, LUNES.atTime(17, 0));
        CitaAgenda pronto = cita(2, LUNES.atTime(9, 0));
        ControladorAgenda controlador = new ControladorAgenda((desde, hasta) -> {
            assertEquals(LUNES, desde);
            assertEquals(DOMINGO, hasta);
            return List.of(tarde, pronto);
        });

        List<CitaAgenda> citas = controlador.cambiarPeriodo(LUNES, DOMINGO);

        assertEquals(List.of(pronto, tarde), citas);
        assertThrows(UnsupportedOperationException.class, () -> citas.add(tarde));
    }

    @Test
    void rangoSinCitasDevuelveListaVacia() {
        assertTrue(sinCitas.cambiarPeriodo(LUNES, DOMINGO).isEmpty());
        assertTrue(new ControladorAgenda((desde, hasta) -> null)
                .cambiarPeriodo(LUNES, LUNES).isEmpty());
    }

    @Test
    void desdePosteriorAHastaLanzaRegla() {
        assertThrows(ReglaNegocioException.class,
                () -> sinCitas.cambiarPeriodo(DOMINGO, LUNES));
    }

    @Test
    void fechasNulasLanzanRegla() {
        assertThrows(ReglaNegocioException.class, () -> sinCitas.cambiarPeriodo(null, DOMINGO));
        assertThrows(ReglaNegocioException.class, () -> sinCitas.cambiarPeriodo(LUNES, null));
    }

    @Test
    void periodoDemasiadoLargoLanzaRegla() {
        assertTrue(sinCitas.cambiarPeriodo(LUNES, LUNES.plusDays(41)).isEmpty());
        assertThrows(ReglaNegocioException.class,
                () -> sinCitas.cambiarPeriodo(LUNES, LUNES.plusDays(42)));
    }

    @Test
    void falloDePersistenciaSePropaga() {
        PersistenciaException fallo = new PersistenciaException("Sin conexión");
        ControladorAgenda controlador = new ControladorAgenda((desde, hasta) -> {
            throw fallo;
        });

        assertSame(fallo, assertThrows(PersistenciaException.class,
                () -> controlador.cambiarPeriodo(LUNES, DOMINGO)));
    }
}
