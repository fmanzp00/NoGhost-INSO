package es.unileon.noghost.reservas;

import es.unileon.noghost.negocio.Ausencia;
import es.unileon.noghost.negocio.Turno;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

/**
 * Contrato de lectura de horarios, ausencias, citas activas y aforo del local para desacoplar
 * {@link GestorDisponibilidad} y los validadores de la base de datos.
 */
public interface FuenteDisponibilidad {

    List<Turno> turnosDe(long idEmpleado, DayOfWeek diaSemana);

    List<Ausencia> ausenciasDe(long idEmpleado, LocalDate fecha);

    List<Cita> citasActivasDelDia(LocalDate fecha);

    int obtenerAforo();
}
