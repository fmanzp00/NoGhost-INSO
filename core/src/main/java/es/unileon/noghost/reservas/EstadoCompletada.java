package es.unileon.noghost.reservas;

/** Estado de una cita ya atendida (patrón State y Singleton, DCD Fig. 8). */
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

    @Override
    public void cobrar(Cita cita) {
        // Una cita ya completada admite el registro de cobro sin cambiar de estado.
    }

    @Override
    public boolean permiteCobrar() {
        return true;
    }
}
