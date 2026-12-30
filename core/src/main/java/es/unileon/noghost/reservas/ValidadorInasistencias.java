package es.unileon.noghost.reservas;

import es.unileon.noghost.usuarios.Cliente;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Eslabón de la cadena de validación (Chain of Responsibility) que impide reservar a un cliente
 * con {@value #LIMITE} o más inasistencias (RF-42). Va el primero de la cadena, así que bloquea
 * la reserva por cualquier canal: la app, Telegram o el mostrador.
 */
public class ValidadorInasistencias extends ValidadorReserva {

    /** A partir de cuántas inasistencias no se puede reservar. */
    public static final int LIMITE = 3;

    private final ToIntFunction<Cliente> inasistencias;

    /** @param inasistencias cuántas citas «No asistido» tiene un cliente */
    public ValidadorInasistencias(ToIntFunction<Cliente> inasistencias) {
        this.inasistencias = Objects.requireNonNull(inasistencias, "inasistencias");
    }

    /** Cuenta las inasistencias entre las citas del cliente (por ejemplo, {@code CitaDAO::deCliente}). */
    public static ToIntFunction<Cliente> contandoEn(Function<Cliente, List<Cita>> citasDe) {
        Objects.requireNonNull(citasDe, "citasDe");
        return cliente -> (int) citasDe.apply(cliente).stream()
                .filter(c -> c.getEstado() == EstadoNoAsistido.getInstancia())
                .count();
    }

    @Override
    protected void comprobar(ReservaBuilder reserva) {
        Cliente cliente = reserva.getCliente();
        if (cliente.getId() == null) {
            return; // Cliente aún sin guardar: no puede tener citas.
        }
        int faltas = inasistencias.applyAsInt(cliente);
        if (faltas >= LIMITE) {
            throw new ClienteBloqueadoException("No se puede reservar: hay " + faltas
                    + " citas a las que no se acudió sin avisar. Con " + LIMITE
                    + " o más, las reservas quedan bloqueadas; habla con el establecimiento.",
                    faltas);
        }
    }
}
