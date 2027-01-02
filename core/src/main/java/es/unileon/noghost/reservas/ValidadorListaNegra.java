package es.unileon.noghost.reservas;

import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.usuarios.Cliente;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Eslabón de la cadena de validación (Chain of Responsibility) que impide reservar a un cliente
 * que figura en la lista negra activa del establecimiento (RF-20, DCD Fig. 29).
 */
public class ValidadorListaNegra extends ValidadorReserva {

    private final Predicate<Cliente> enListaNegra;

    /** @param enListaNegra devuelve {@code true} si el cliente tiene un bloqueo vigente */
    public ValidadorListaNegra(Predicate<Cliente> enListaNegra) {
        this.enListaNegra = Objects.requireNonNull(enListaNegra, "enListaNegra");
    }

    @Override
    protected void comprobar(ReservaBuilder reserva) {
        Cliente cliente = reserva.getCliente();
        if (cliente.getId() == null) {
            return;
        }
        if (enListaNegra.test(cliente)) {
            throw new ReglaNegocioException(
                    "Tu cuenta está bloqueada en la lista negra del establecimiento y no puedes realizar reservas.");
        }
    }
}
