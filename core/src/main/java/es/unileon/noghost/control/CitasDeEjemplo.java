package es.unileon.noghost.control;

import es.unileon.noghost.control.CitaAgenda.Estado;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Citas inventadas de la semana actual, para la demostración mientras no exista la tabla de citas.
 * Con el mismo reloj se obtienen siempre las mismas.
 */
public class CitasDeEjemplo implements ConsultaCitas {

    // TODO(PT1.E): sustituir por CitaDAO de Erik.

    private final Clock reloj;

    /** Citas de la semana actual según el reloj del sistema. */
    public CitasDeEjemplo() {
        this(Clock.systemDefaultZone());
    }

    /** Citas de la semana actual según el reloj indicado. */
    public CitasDeEjemplo(Clock reloj) {
        this.reloj = Objects.requireNonNull(reloj);
    }

    @Override
    public List<CitaAgenda> citasEntre(LocalDate desde, LocalDate hasta) {
        return generar().stream()
                .filter(c -> !c.dia().isBefore(desde) && !c.dia().isAfter(hasta))
                .toList();
    }

    /** La semana completa, en orden cronológico. */
    private List<CitaAgenda> generar() {
        LocalDate lunes = ModoAgenda.SEMANA.desde(LocalDate.now(reloj));
        LocalDate martes = lunes.plusDays(1);
        LocalDate miercoles = lunes.plusDays(2);
        LocalDate jueves = lunes.plusDays(3);
        LocalDate viernes = lunes.plusDays(4);
        LocalDate sabado = lunes.plusDays(5);
        return List.of(
                corte(1, lunes, 9, 0, "Ana", Estado.COMPLETADA),
                tinte(2, lunes, 11, 0, "Luis", Estado.COMPLETADA),
                manicura(3, lunes, 17, 0, "Marta", Estado.NO_ASISTIDO),
                manicura(4, martes, 10, 0, "Marta", Estado.COMPLETADA),
                corte(5, martes, 16, 30, "Ana", Estado.CANCELADA),
                tinte(6, miercoles, 9, 30, "Ana", Estado.COMPLETADA),
                corte(7, miercoles, 12, 0, "Luis", Estado.CANCELADA_SIN_CARGO),
                corte(8, jueves, 10, 0, "Luis", Estado.PENDIENTE),
                manicura(9, jueves, 10, 0, "Marta", Estado.PENDIENTE),
                tinte(10, jueves, 18, 0, "Ana", Estado.PENDIENTE),
                corte(11, viernes, 9, 0, "Marta", Estado.PENDIENTE),
                manicura(12, viernes, 13, 0, "Ana", Estado.PENDIENTE),
                tinte(13, viernes, 16, 0, "Luis", Estado.PENDIENTE),
                corte(14, sabado, 11, 30, "Ana", Estado.PENDIENTE),
                corte(15, sabado, 19, 30, "Luis", Estado.PENDIENTE));
    }

    private static CitaAgenda corte(int id, LocalDate dia, int hora, int minuto,
            String profesional, Estado estado) {
        return cita(id, dia, hora, minuto, "Corte de pelo", 30, profesional, estado);
    }

    private static CitaAgenda tinte(int id, LocalDate dia, int hora, int minuto,
            String profesional, Estado estado) {
        return cita(id, dia, hora, minuto, "Tinte completo", 90, profesional, estado);
    }

    private static CitaAgenda manicura(int id, LocalDate dia, int hora, int minuto,
            String profesional, Estado estado) {
        return cita(id, dia, hora, minuto, "Manicura", 45, profesional, estado);
    }

    private static CitaAgenda cita(int id, LocalDate dia, int hora, int minuto, String servicio,
            int duracionMin, String profesional, Estado estado) {
        var inicio = dia.atTime(hora, minuto);
        return new CitaAgenda(id, inicio, inicio.plusMinutes(duracionMin), servicio,
                "Cliente " + id, profesional, estado);
    }
}
