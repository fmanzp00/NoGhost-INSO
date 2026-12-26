package es.unileon.noghost.reservas;

/** Estado inicial de toda cita confirmada (DCD Fig. 8, Singleton). */
public final class EstadoPendiente extends EstadoCita {

    public static final String NOMBRE = "Pendiente";
    private static final EstadoPendiente INSTANCIA = new EstadoPendiente();

    private EstadoPendiente() {
    }

    public static EstadoPendiente getInstancia() {
        return INSTANCIA;
    }

    @Override
    public String getNombre() {
        return NOMBRE;
    }
}
