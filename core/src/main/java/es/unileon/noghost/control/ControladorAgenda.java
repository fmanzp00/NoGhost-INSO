package es.unileon.noghost.control;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Controlador GRASP de la agenda (RF-33, CU-33): las vistas piden aquí las citas y no usan el
 * DAO (MVC).
 *
 * <p>El diagrama de secuencia del sistema (Fig. 47) define {@code cambiarVista(modo, fecha)} y
 * {@code cambiarPeriodo(sentido)}, y el de clases {@code cambiarPeriodo(desde, hasta)}: se usa la
 * firma del diagrama de clases y el cálculo del rango va en {@link ModoAgenda}.
 */
public class ControladorAgenda {

    /** Seis semanas: lo máximo que puede abarcar una vista de la agenda. */
    private static final int MAXIMO_DIAS = 42;

    private final ConsultaCitas consulta;

    /** Controlador que obtiene las citas de la consulta indicada. */
    public ControladorAgenda(ConsultaCitas consulta) {
        this.consulta = Objects.requireNonNull(consulta);
    }

    /**
     * Citas del periodo, ambas fechas incluidas, ordenadas por inicio.
     *
     * @return lista no modificable, vacía si no hay citas
     * @throws ReglaNegocioException si el periodo no es válido
     * @throws PersistenciaException si falla la consulta
     */
    public List<CitaAgenda> cambiarPeriodo(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null) {
            throw new ReglaNegocioException("Indica las fechas del periodo.");
        }
        if (desde.isAfter(hasta)) {
            throw new ReglaNegocioException(
                    "La fecha inicial no puede ser posterior a la final.");
        }
        if (ChronoUnit.DAYS.between(desde, hasta) >= MAXIMO_DIAS) {
            throw new ReglaNegocioException("El periodo no puede superar seis semanas.");
        }
        List<CitaAgenda> citas = consulta.citasEntre(desde, hasta);
        if (citas == null) {
            return List.of();
        }
        return citas.stream().sorted(Comparator.comparing(CitaAgenda::inicio)).toList();
    }
}
