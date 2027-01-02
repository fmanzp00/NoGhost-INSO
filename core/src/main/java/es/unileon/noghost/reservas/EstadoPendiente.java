package es.unileon.noghost.reservas;

import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.usuarios.Empleado;

/** Estado inicial de toda cita confirmada (patrón State y Singleton, DCD Fig. 8). */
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

    @Override
    public void cancelar(Cita cita) {
        cita.cambiarEstado(EstadoCancelada.getInstancia());
    }

    @Override
    public void marcarNoAsistido(Cita cita) {
        cita.cambiarEstado(EstadoNoAsistido.getInstancia());
    }

    @Override
    public void completar(Cita cita) {
        cita.cambiarEstado(EstadoCompletada.getInstancia());
    }

    @Override
    public void perdonar(Cita cita) {
        cita.cambiarEstado(EstadoCanceladaSinCargo.getInstancia());
    }

    @Override
    public void cobrar(Cita cita) {
        cita.cambiarEstado(EstadoCompletada.getInstancia());
    }

    @Override
    public void modificar(Cita cita, Empleado nuevoProfesional, FranjaHoraria nuevaFranja) {
        cita.reprogramar(nuevoProfesional, nuevaFranja);
    }

    @Override
    public boolean permiteCancelar() {
        return true;
    }

    @Override
    public boolean permiteCobrar() {
        return true;
    }

    @Override
    public boolean permiteModificar() {
        return true;
    }
}
