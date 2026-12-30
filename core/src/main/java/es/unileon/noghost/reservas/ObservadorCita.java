package es.unileon.noghost.reservas;

/**
 * Quien quiere enterarse de los cambios de las citas (patrón Observer): la auditoría, los avisos
 * al cliente, la agenda de la ventana... Se apunta con {@link PublicadorEventos#suscribir}.
 */
@FunctionalInterface
public interface ObservadorCita {

    /**
     * Se llama cada vez que se publica un evento. Debe ser rápido: se ejecuta en el mismo hilo
     * (y en la misma transacción) que la operación que lo publica.
     */
    void actualizar(EventoCita evento);
}
