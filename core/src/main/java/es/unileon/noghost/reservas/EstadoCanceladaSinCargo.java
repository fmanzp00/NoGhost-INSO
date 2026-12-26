package es.unileon.noghost.reservas;

/** Estado de una cita cuya penalización ha sido perdonada (DCD Fig. 8, Singleton). */
public final class EstadoCanceladaSinCargo extends EstadoCita {

    public static final String NOMBRE = "Cancelada sin cargo";
    private static final EstadoCanceladaSinCargo INSTANCIA = new EstadoCanceladaSinCargo();

    private EstadoCanceladaSinCargo() {
    }

    public static EstadoCanceladaSinCargo getInstancia() {
        return INSTANCIA;
    }

    @Override
    public String getNombre() {
        return NOMBRE;
    }
}
