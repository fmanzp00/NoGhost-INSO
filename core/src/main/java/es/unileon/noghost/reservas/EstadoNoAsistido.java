package es.unileon.noghost.reservas;

/** Estado de una cita a la que el cliente no se presentó (patrón State y Singleton, DCD Fig. 8). */
public final class EstadoNoAsistido extends EstadoCita {

    public static final String NOMBRE = "No asistido";
    private static final EstadoNoAsistido INSTANCIA = new EstadoNoAsistido();

    private EstadoNoAsistido() {
    }

    public static EstadoNoAsistido getInstancia() {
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
