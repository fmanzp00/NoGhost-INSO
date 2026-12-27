package es.unileon.noghost.reservas;

/** Estado de una cita atendida y cobrada (DCD Fig. 8, Singleton). */
public final class EstadoCompletada extends EstadoCita {

    public static final String NOMBRE = "Completada";
    private static final EstadoCompletada INSTANCIA = new EstadoCompletada();

    private EstadoCompletada() {
    }

    public static EstadoCompletada getInstancia() {
        return INSTANCIA;
    }

    @Override
    public String getNombre() {
        return NOMBRE;
    }
}
