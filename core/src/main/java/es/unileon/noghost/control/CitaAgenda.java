package es.unileon.noghost.control;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Datos de solo lectura de una cita para pintarla en la agenda (RF-33, CU-33).
 *
 * <p>Sustituye a Cita (Erik) en la agenda hasta que exista; cuando entre, CitaAgenda se
 * construirá desde Cita o ModeloAgenda pasará a usar Cita.
 *
 * @param id identificador de la cita
 * @param inicio fecha y hora de inicio
 * @param fin fecha y hora de fin, posterior al inicio
 * @param servicio nombre del servicio
 * @param cliente nombre del cliente
 * @param profesional nombre de quien la atiende
 * @param estado situación de la cita
 */
public record CitaAgenda(long id, LocalDateTime inicio, LocalDateTime fin, String servicio,
        String cliente, String profesional, Estado estado) {

    /** Situación de una cita. */
    public enum Estado {
        PENDIENTE("Pendiente"),
        COMPLETADA("Completada"),
        CANCELADA("Cancelada"),
        NO_ASISTIDO("No asistido"),
        CANCELADA_SIN_CARGO("Cancelada sin cargo");

        private final String nombre;

        Estado(String nombre) {
            this.nombre = nombre;
        }

        /** Nombre del estado tal como se muestra al usuario. */
        public String nombre() {
            return nombre;
        }
    }

    /**
     * Comprueba que la cita está completa.
     *
     * @throws IllegalArgumentException si falta algún dato o el fin no es posterior al inicio
     */
    public CitaAgenda {
        if (inicio == null || fin == null || servicio == null || cliente == null
                || profesional == null || estado == null) {
            throw new IllegalArgumentException("Faltan datos de la cita " + id);
        }
        if (!fin.isAfter(inicio)) {
            throw new IllegalArgumentException("La cita " + id + " no termina después de empezar");
        }
    }

    /** Día en el que empieza la cita. */
    public LocalDate dia() {
        return inicio.toLocalDate();
    }
}
