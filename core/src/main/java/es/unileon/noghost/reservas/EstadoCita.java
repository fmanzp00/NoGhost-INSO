package es.unileon.noghost.reservas;

import java.util.Locale;

/**
 * Estado de una {@link Cita} (DCD Fig. 8).
 *
 * <p>En la Fase 1 define la identidad única de cada uno de los cinco estados con los nombres que
 * usa la agenda. En la Fase 2 (PT2.E) incorpora las transiciones del patrón State.
 */
public abstract class EstadoCita {

    protected EstadoCita() {
    }

    /** Nombre visible del estado en la interfaz y en la base de datos. */
    public abstract String getNombre();

    /** Resuelve la instancia única correspondiente al nombre guardado. */
    public static EstadoCita desdeNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del estado de la cita es obligatorio.");
        }
        return switch (nombre.strip().toLowerCase(Locale.ROOT)) {
            case "pendiente" -> EstadoPendiente.getInstancia();
            case "completada" -> EstadoCompletada.getInstancia();
            case "cancelada" -> EstadoCancelada.getInstancia();
            case "no asistido", "no_asistido", "noasistido" -> EstadoNoAsistido.getInstancia();
            case "cancelada sin cargo", "cancelada_sin_cargo", "canceladasincargo" ->
                    EstadoCanceladaSinCargo.getInstancia();
            default -> throw new IllegalArgumentException("Estado de cita desconocido: " + nombre);
        };
    }

    @Override
    public String toString() {
        return getNombre();
    }
}
