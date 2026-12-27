package es.unileon.noghost.control;

import es.unileon.noghost.usuarios.Cliente;
import java.util.Objects;

/**
 * Lo que ve el empleado al buscar a un cliente por su teléfono (CU-42 paso 3): quién es y cuántas
 * veces ha faltado a una cita.
 *
 * @param inasistencias citas en estado «No asistido» (RF-02)
 */
public record FichaCliente(Cliente cliente, int inasistencias) {

    public FichaCliente {
        Objects.requireNonNull(cliente, "cliente");
        if (inasistencias < 0) {
            throw new IllegalArgumentException("Las inasistencias no pueden ser negativas");
        }
    }

    /** {@code true} si ha llegado al límite y no se le puede reservar (CU-42 4a). */
    public boolean estaBloqueado() {
        return inasistencias >= ControladorReservaPresencial.LIMITE_INASISTENCIAS
                || !cliente.estaActiva();
    }
}
