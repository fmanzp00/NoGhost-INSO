package es.unileon.noghost.antighosting;

import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.persistencia.BloqueoDAO;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Servicio de gestión de la lista negra de clientes y levantamiento automático de bloqueos
 * vencidos (RF-20).
 *
 * <p>Expone los pasos {@link #buscarBloqueosVencidos()} y {@link #procesarBloqueoVencido(Bloqueo)}
 * listos para ser invocados directamente desde {@code TareaFinBloqueos} sobre la plantilla
 * {@code TareaProgramada<Bloqueo>} (Template Method).
 */
public class GestorListaNegra {

    private final Consumer<Bloqueo> guardarBloqueo;
    private final BiPredicate<Long, LocalDateTime> estaBloqueado;
    private final Function<LocalDateTime, List<Bloqueo>> buscarVencidos;
    private final BiPredicate<Long, LocalDateTime> levantarBloqueo;
    private final Clock reloj;

    public GestorListaNegra() {
        this(new BloqueoDAO(), Clock.systemDefaultZone());
    }

    public GestorListaNegra(BloqueoDAO dao, Clock reloj) {
        this(
                Objects.requireNonNull(dao, "dao")::guardar,
                dao::estaEnListaNegra,
                dao::buscarVencidos,
                dao::levantar,
                reloj);
    }

    public GestorListaNegra(
            Consumer<Bloqueo> guardarBloqueo,
            BiPredicate<Long, LocalDateTime> estaBloqueado,
            Function<LocalDateTime, List<Bloqueo>> buscarVencidos,
            BiPredicate<Long, LocalDateTime> levantarBloqueo,
            Clock reloj) {
        this.guardarBloqueo = Objects.requireNonNull(guardarBloqueo, "guardarBloqueo");
        this.estaBloqueado = Objects.requireNonNull(estaBloqueado, "estaBloqueado");
        this.buscarVencidos = Objects.requireNonNull(buscarVencidos, "buscarVencidos");
        this.levantarBloqueo = Objects.requireNonNull(levantarBloqueo, "levantarBloqueo");
        this.reloj = Objects.requireNonNull(reloj, "reloj");
    }

    /** Registra un nuevo bloqueo en la lista negra (temporal si {@code fechaFin != null}, o indefinido). */
    public Bloqueo bloquearCliente(long idCliente, String motivo, LocalDateTime fechaFin) {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        if (estaBloqueado.test(idCliente, ahora)) {
            throw new ReglaNegocioException("El cliente ya tiene un bloqueo activo en la lista negra.");
        }
        if (fechaFin != null && !fechaFin.isAfter(ahora)) {
            throw new ReglaNegocioException("La fecha de fin del bloqueo debe ser futura.");
        }
        Bloqueo bloqueo = Bloqueo.nuevo(idCliente, motivo, ahora, fechaFin);
        guardarBloqueo.accept(bloqueo);
        return bloqueo;
    }

    /** Comprueba si el cliente tiene un bloqueo vigente en este momento. */
    public boolean estaBloqueado(long idCliente) {
        return estaBloqueado.test(idCliente, LocalDateTime.now(reloj));
    }

    /** Devuelve los bloqueos temporales cuya fecha de fin ya se ha cumplido. */
    public List<Bloqueo> buscarBloqueosVencidos() {
        return buscarVencidos.apply(LocalDateTime.now(reloj));
    }

    /** Levanta un bloqueo vencido concreto y actualiza su estado en memoria y persistencia. */
    public boolean procesarBloqueoVencido(Bloqueo bloqueo) {
        if (bloqueo == null || bloqueo.getId() == null) {
            return false;
        }
        LocalDateTime ahora = LocalDateTime.now(reloj);
        if (!bloqueo.estaVencido(ahora)) {
            return false;
        }
        boolean levantado = levantarBloqueo.test(bloqueo.getId(), ahora);
        if (levantado) {
            bloqueo.levantar(ahora);
        }
        return levantado;
    }

    /** Levanta todos los bloqueos vencidos en este instante y devuelve cuántos se han levantado. */
    public int levantarBloqueosVencidos() {
        int levantados = 0;
        for (Bloqueo bloqueo : buscarBloqueosVencidos()) {
            if (procesarBloqueoVencido(bloqueo)) {
                levantados++;
            }
        }
        return levantados;
    }
}
