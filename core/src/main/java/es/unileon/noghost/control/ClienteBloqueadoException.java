package es.unileon.noghost.control;

import es.unileon.noghost.comunes.ReglaNegocioException;

/**
 * CU-42 4a: el cliente ha faltado a {@value ControladorReservaPresencial#LIMITE_INASISTENCIAS} o
 * más citas (o su cuenta no está activa) y no se le puede reservar. La vista lo muestra en una
 * alerta modal con el número de inasistencias; el empleado no puede saltársela.
 */
public class ClienteBloqueadoException extends ReglaNegocioException {

    private final int inasistencias;

    public ClienteBloqueadoException(String mensaje, int inasistencias) {
        super(mensaje);
        this.inasistencias = inasistencias;
    }

    public int getInasistencias() {
        return inasistencias;
    }
}
