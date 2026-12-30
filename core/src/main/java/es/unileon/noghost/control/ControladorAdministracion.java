package es.unileon.noghost.control;

import es.unileon.noghost.antighosting.EstadoPenalizacion;
import es.unileon.noghost.antighosting.Penalizacion;
import es.unileon.noghost.comunes.GestorConexiones;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.persistencia.CitaDAO;
import es.unileon.noghost.persistencia.PenalizacionDAO;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.reservas.EventoCita;
import es.unileon.noghost.reservas.PublicadorEventos;
import es.unileon.noghost.reservas.TipoEvento;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.LongFunction;
import java.util.function.Supplier;

/**
 * Controlador GRASP de administración para perdonar penalizaciones por causa mayor (RF-32, CU-32).
 *
 * <p>Delega la validez del cambio de estado en el patrón State ({@link Cita#perdonar()}), anula
 * la penalización en la misma transacción y publica {@link TipoEvento#PERDONADA} en
 * {@link PublicadorEventos} para que quede auditado.
 */
public class ControladorAdministracion implements OperacionesAdministracion {

    static final String FALTA_JUSTIFICACION = "Debes indicar la justificación de causa mayor.";
    static final String CITA_INEXISTENTE = "La cita indicada no existe.";

    private final LongFunction<Optional<Cita>> buscarCita;
    private final Consumer<Cita> actualizarCita;
    private final LongFunction<Optional<Penalizacion>> buscarPenalizacionPorCita;
    private final Consumer<Penalizacion> actualizarPenalizacion;
    private final PublicadorEventos publicador;
    private final ControladorCitasImpl.EjecutorTransaccion transaccion;

    public ControladorAdministracion() {
        this(new CitaDAO(), new PenalizacionDAO(), PublicadorEventos.getInstancia());
    }

    public ControladorAdministracion(
            CitaDAO citaDAO,
            PenalizacionDAO penalizacionDAO,
            PublicadorEventos publicador) {
        this(
                citaDAO::buscar,
                citaDAO::actualizar,
                penalizacionDAO::buscarPorCita,
                penalizacionDAO::actualizarEstado,
                publicador,
                GestorConexiones.getInstancia()::enTransaccion);
    }

    public ControladorAdministracion(
            LongFunction<Optional<Cita>> buscarCita,
            Consumer<Cita> actualizarCita,
            LongFunction<Optional<Penalizacion>> buscarPenalizacionPorCita,
            Consumer<Penalizacion> actualizarPenalizacion,
            PublicadorEventos publicador,
            ControladorCitasImpl.EjecutorTransaccion transaccion) {
        this.buscarCita = Objects.requireNonNull(buscarCita, "buscarCita");
        this.actualizarCita = Objects.requireNonNull(actualizarCita, "actualizarCita");
        this.buscarPenalizacionPorCita =
                Objects.requireNonNull(buscarPenalizacionPorCita, "buscarPenalizacionPorCita");
        this.actualizarPenalizacion =
                Objects.requireNonNull(actualizarPenalizacion, "actualizarPenalizacion");
        this.publicador = Objects.requireNonNull(publicador, "publicador");
        this.transaccion = Objects.requireNonNull(transaccion, "transaccion");
    }

    @Override
    public Cita perdonar(long idCita, String justificacion) {
        if (justificacion == null || justificacion.isBlank()) {
            throw new ReglaNegocioException(FALTA_JUSTIFICACION);
        }
        String motivoLimpio = justificacion.strip();

        Cita citaPerdonada = transaccion.ejecutar(() -> {
            Cita cita = buscarCita.apply(idCita)
                    .orElseThrow(() -> new ReglaNegocioException(CITA_INEXISTENTE));
            cita.perdonar();
            actualizarCita.accept(cita);

            buscarPenalizacionPorCita.apply(idCita).ifPresent(penalizacion -> {
                if (penalizacion.getEstado() != EstadoPenalizacion.ANULADA) {
                    penalizacion.anular();
                    actualizarPenalizacion.accept(penalizacion);
                }
            });
            return cita;
        });

        publicador.notificar(new EventoCita(
                TipoEvento.PERDONADA,
                citaPerdonada.getId(),
                citaPerdonada.getCliente(),
                true,
                motivoLimpio));
        return citaPerdonada;
    }

    /** Utilidad para crear un ejecutor sin BD en pruebas de integración ligera. */
    static ControladorCitasImpl.EjecutorTransaccion transaccionDirecta() {
        return new ControladorCitasImpl.EjecutorTransaccion() {
            @Override
            public <T> T ejecutar(Supplier<T> operacion) {
                return operacion.get();
            }
        };
    }
}
