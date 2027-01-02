package es.unileon.noghost.reservas;

import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.usuarios.Empleado;
import java.util.Locale;

/**
 * Estado de una {@link Cita} (patrón State, DCD Fig. 8).
 *
 * <p>Cada subclase representa un estado concreto (Singleton) y define únicamente las transiciones
 * válidas desde él; cualquier operación no permitida lanza {@link ReglaNegocioException}.
 */
public abstract class EstadoCita {

    protected EstadoCita() {
    }

    /** Nombre visible del estado en la interfaz y en la base de datos. */
    public abstract String getNombre();

    /** Cancela la cita si el estado actual lo permite. */
    public void cancelar(Cita cita) {
        throw new ReglaNegocioException(
                "No se puede cancelar una cita en estado «" + getNombre() + "».");
    }

    /** Marca la cita como no asistida si el estado actual lo permite. */
    public void marcarNoAsistido(Cita cita) {
        throw new ReglaNegocioException(
                "No se puede marcar como no asistida una cita en estado «" + getNombre() + "».");
    }

    /** Marca la cita como completada si el estado actual lo permite. */
    public void completar(Cita cita) {
        throw new ReglaNegocioException(
                "No se puede completar una cita en estado «" + getNombre() + "».");
    }

    /** Perdona una penalización por causa mayor pasando la cita a cancelada sin cargo. */
    public void perdonar(Cita cita) {
        throw new ReglaNegocioException(
                "No se puede perdonar una cita en estado «" + getNombre() + "».");
    }

    /** Registra el cobro de la cita si el estado actual lo admite. */
    public void cobrar(Cita cita) {
        throw new ReglaNegocioException(
                "No se puede cobrar una cita en estado «" + getNombre() + "».");
    }

    /** Modifica profesional y franja de la cita si el estado actual lo permite (RF-35). */
    public void modificar(Cita cita, Empleado nuevoProfesional, FranjaHoraria nuevaFranja) {
        throw new ReglaNegocioException(
                "No se puede modificar una cita en estado «" + getNombre() + "».");
    }

    /** Indica si la cita se puede cancelar desde este estado. */
    public boolean permiteCancelar() {
        return false;
    }

    /** Indica si la cita admite cobro desde este estado. */
    public boolean permiteCobrar() {
        return false;
    }

    /** Indica si la cita se puede modificar desde este estado. */
    public boolean permiteModificar() {
        return false;
    }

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
