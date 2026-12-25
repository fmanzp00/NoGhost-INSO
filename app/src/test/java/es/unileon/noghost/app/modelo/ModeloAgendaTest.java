package es.unileon.noghost.app.modelo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.control.CitaAgenda;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import javafx.collections.ListChangeListener;
import org.junit.jupiter.api.Test;

class ModeloAgendaTest {

    private static final LocalDate LUNES = LocalDate.of(2026, 12, 21);

    private static final CitaAgenda LUNES_PRONTO = cita(1, LUNES.atTime(9, 0), "Marta");
    private static final CitaAgenda LUNES_TARDE = cita(2, LUNES.atTime(17, 0), "Ana");
    private static final CitaAgenda MIERCOLES = cita(3, LUNES.plusDays(2).atTime(10, 0), "Ana");

    private final ModeloAgenda modelo = new ModeloAgenda();

    private static CitaAgenda cita(long id, LocalDateTime inicio, String profesional) {
        return new CitaAgenda(id, inicio, inicio.plusMinutes(30), "Corte de pelo", "Cliente " + id,
                profesional, CitaAgenda.Estado.PENDIENTE);
    }

    @Test
    void agrupaPorDiaConDiasVaciosYOrdenadas() {
        modelo.getCitas().setAll(MIERCOLES, LUNES_TARDE, LUNES_PRONTO);

        var dias = modelo.porDia(LUNES, LUNES.plusDays(2));

        assertEquals(List.of(LUNES, LUNES.plusDays(1), LUNES.plusDays(2)),
                List.copyOf(dias.keySet()));
        assertEquals(List.of(LUNES_PRONTO, LUNES_TARDE), dias.get(LUNES));
        assertTrue(dias.get(LUNES.plusDays(1)).isEmpty());
        assertEquals(List.of(MIERCOLES), dias.get(LUNES.plusDays(2)));
    }

    @Test
    void agrupaPorProfesional() {
        modelo.cargar(List.of(LUNES_PRONTO, LUNES_TARDE, MIERCOLES));

        var profesionales = modelo.porProfesional(LUNES);

        assertEquals(List.of("Ana", "Marta"), List.copyOf(profesionales.keySet()));
        assertEquals(List.of(LUNES_TARDE), profesionales.get("Ana"));
        assertEquals(List.of(LUNES_PRONTO), profesionales.get("Marta"));
    }

    @Test
    void refrescarSustituyeLaCitaExistente() {
        modelo.cargar(List.of(LUNES_PRONTO, LUNES_TARDE, MIERCOLES));
        CitaAgenda cambiada = cita(2, LUNES.atTime(18, 0), "Luis");

        modelo.refrescar(cambiada);

        assertEquals(List.of(LUNES_PRONTO, cambiada, MIERCOLES), modelo.getCitas());
    }

    @Test
    void refrescarAnadeUnaNuevaEnOrden() {
        modelo.cargar(List.of(LUNES_PRONTO, MIERCOLES));

        modelo.refrescar(LUNES_TARDE);

        assertEquals(List.of(LUNES_PRONTO, LUNES_TARDE, MIERCOLES), modelo.getCitas());
    }

    @Test
    void refrescarAvisaALosObservadoresDeLaLista() {
        modelo.cargar(List.of(LUNES_PRONTO));
        AtomicInteger avisos = new AtomicInteger();
        modelo.getCitas().addListener(
                (ListChangeListener<CitaAgenda>) cambio -> avisos.incrementAndGet());

        modelo.refrescar(LUNES_TARDE);
        modelo.refrescar(cita(1, LUNES.atTime(9, 30), "Marta"));

        assertEquals(2, avisos.get());
    }

    @Test
    void cargarOrdenaCronologicamente() {
        modelo.cargar(List.of(MIERCOLES, LUNES_TARDE, LUNES_PRONTO));

        assertEquals(List.of(LUNES_PRONTO, LUNES_TARDE, MIERCOLES), modelo.getCitas());
    }
}
