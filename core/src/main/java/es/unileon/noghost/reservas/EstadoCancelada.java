package es.unileon.noghost.reservas;

/** Estado de una cita cancelada (patrón State y Singleton, DCD Fig. 8). */
public final class EstadoCancelada extends EstadoCita {

    public static final String NOMBRE = "Cancelada";
    private static final EstadoCancelada INSTANCIA = new EstadoCancelada();

    private EstadoCancelada() {
    }

    public static EstadoCancelada getInstancia() {
        return INSTANCIA;
    }

    @Override
    public String getNombre() {
        return NOMBRE;
    }

    @Override
    public void perdonar(Cita cita) {
        cita.cambiarEstado(EstadoCanceladaSinCargo.getInstancia());
    }
}
