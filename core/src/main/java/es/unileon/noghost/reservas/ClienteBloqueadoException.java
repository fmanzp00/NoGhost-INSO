package es.unileon.noghost.reservas;

import es.unileon.noghost.comunes.ReglaNegocioException;

/**
 * El cliente ha faltado a {@value ValidadorInasistencias#LIMITE} o más citas sin avisar (o su
 * cuenta no está activa) y no se le puede reservar por ningún canal (RF-42, CU-42 4a). En la
 * reserva del local la vista lo muestra en una alerta modal con el número de inasistencias.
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
