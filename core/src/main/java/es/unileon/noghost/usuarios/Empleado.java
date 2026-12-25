package es.unileon.noghost.usuarios;

/**
 * Empleado del local (DCD Fig. 4).
 * Stub de contrato (PT2.F): solo lo que usan ServicioCobros y ControladorCitas.
 * Lo completa Jonatan; al llegar su versión, se queda la suya.
 */
public final class Empleado {

    private final long id;

    public Empleado(long id) {
        if (id < 0) {
            throw new IllegalArgumentException("El identificador del empleado no puede ser negativo.");
        }
        this.id = id;
    }

    public long getId() {
        return id;
    }
}
