package es.unileon.noghost.control;

import es.unileon.noghost.antighosting.Penalizacion;
import es.unileon.noghost.antighosting.PoliticaAntiGhosting;
import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.GestorConexiones;
import es.unileon.noghost.comunes.Porcentaje;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.pagos.ServicioCobros;
import es.unileon.noghost.pagos.ServicioCobrosFalso;
import es.unileon.noghost.persistencia.CitaDAO;
import es.unileon.noghost.persistencia.PenalizacionDAO;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.reservas.EstadoPendiente;
import es.unileon.noghost.reservas.EventoCita;
import es.unileon.noghost.reservas.PublicadorEventos;
import es.unileon.noghost.reservas.TipoEvento;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.LongFunction;
import java.util.function.Supplier;

/**
 * Implementación del controlador GRASP de gestión de citas: cancelación (RF-04, CU-04),
 * marcado de inasistencia (RF-02, CU-02) y consulta de detalle.
 */
public class ControladorCitasImpl implements ControladorCitas {

    /** Ejecuta una operación de forma atómica (transacción JDBC en producción). */
    @FunctionalInterface
    public interface EjecutorTransaccion {
        <T> T ejecutar(Supplier<T> operacion);
    }

    private final LongFunction<Optional<Cita>> buscarCita;
    private final LongFunction<List<Cita>> citasDeCliente;
    private final Consumer<Cita> actualizarCita;
    private final LongFunction<Optional<Penalizacion>> buscarPenalizacionPorCita;
    private final Consumer<Penalizacion> guardarPenalizacion;
    private final Consumer<Penalizacion> actualizarPenalizacion;
    private final PoliticaAntiGhosting politica;
    private final ServicioCobros servicioCobros;
    private final PublicadorEventos publicador;
    private final EjecutorTransaccion transaccion;

    private Long idCitaSeleccionada;

    public ControladorCitasImpl() {
        this(Clock.systemDefaultZone());
    }

    public ControladorCitasImpl(Clock reloj) {
        this(new CitaDAO(), new PenalizacionDAO(), new ServicioCobrosFalso(reloj),
                PublicadorEventos.getInstancia(), reloj);
    }

    public ControladorCitasImpl(
            CitaDAO citaDAO,
            PenalizacionDAO penalizacionDAO,
            ServicioCobros servicioCobros,
            PublicadorEventos publicador,
            Clock reloj) {
        this(
                citaDAO::buscar,
                citaDAO::deCliente,
                citaDAO::actualizar,
                penalizacionDAO::buscarPorCita,
                penalizacionDAO::guardar,
                penalizacionDAO::actualizarEstado,
                new PoliticaAntiGhosting(reloj),
                servicioCobros,
                publicador,
                GestorConexiones.getInstancia()::enTransaccion);
    }

    public ControladorCitasImpl(
            LongFunction<Optional<Cita>> buscarCita,
            LongFunction<List<Cita>> citasDeCliente,
            Consumer<Cita> actualizarCita,
            LongFunction<Optional<Penalizacion>> buscarPenalizacionPorCita,
            Consumer<Penalizacion> guardarPenalizacion,
            Consumer<Penalizacion> actualizarPenalizacion,
            PoliticaAntiGhosting politica,
            ServicioCobros servicioCobros,
            PublicadorEventos publicador,
            EjecutorTransaccion transaccion) {
        this.buscarCita = Objects.requireNonNull(buscarCita, "buscarCita");
        this.citasDeCliente = Objects.requireNonNull(citasDeCliente, "citasDeCliente");
        this.actualizarCita = Objects.requireNonNull(actualizarCita, "actualizarCita");
        this.buscarPenalizacionPorCita =
                Objects.requireNonNull(buscarPenalizacionPorCita, "buscarPenalizacionPorCita");
        this.guardarPenalizacion = Objects.requireNonNull(guardarPenalizacion, "guardarPenalizacion");
        this.actualizarPenalizacion =
                Objects.requireNonNull(actualizarPenalizacion, "actualizarPenalizacion");
        this.politica = Objects.requireNonNull(politica, "politica");
        this.servicioCobros = Objects.requireNonNull(servicioCobros, "servicioCobros");
        this.publicador = Objects.requireNonNull(publicador, "publicador");
        this.transaccion = Objects.requireNonNull(transaccion, "transaccion");
    }

    @Override
    public List<CitaPendiente> verCitasPendientes(long idCliente) {
        return citasDeCliente.apply(idCliente).stream()
                .filter(c -> c.getEstado() == EstadoPendiente.getInstancia())
                .map(ControladorCitasImpl::aResumenPendiente)
                .toList();
    }

    @Override
    public CitaPendiente seleccionarCita(long idCita) {
        Cita cita = obtenerCitaExistente(idCita);
        if (cita.getEstado() != EstadoPendiente.getInstancia()) {
            throw new ReglaNegocioException(
                    "La cita no está pendiente (estado actual: " + cita.getEstado().getNombre() + ").");
        }
        this.idCitaSeleccionada = cita.getId();
        return aResumenPendiente(cita);
    }

    @Override
    public void confirmarCancelacion() {
        if (idCitaSeleccionada == null) {
            throw new ReglaNegocioException("Selecciona una cita antes de cancelarla.");
        }
        long id = idCitaSeleccionada;
        idCitaSeleccionada = null;
        confirmarCancelacion(id, false, null);
    }

    /** Devuelve los datos completos de la cita, su penalización y la estimación de cancelación. */
    public DetalleCita consultarDetalle(long idCita) {
        Cita cita = obtenerCitaExistente(idCita);
        Optional<Penalizacion> penalizacion = buscarPenalizacionPorCita.apply(idCita);
        Porcentaje porcentaje = cita.permiteCancelar()
                ? politica.porcentajeCancelacion(cita)
                : Porcentaje.CERO;
        Dinero coste = cita.permiteCancelar()
                ? politica.estimarCosteCancelacion(cita)
                : Dinero.CERO;
        return new DetalleCita(cita, penalizacion, porcentaje, coste);
    }

    @Override
    public Optional<Penalizacion> confirmarCancelacion(long idCita, boolean porLocal, String motivo) {
        ResultadoCambio resultado = transaccion.ejecutar(() -> {
            Cita cita = obtenerCitaExistente(idCita);
            cita.cancelar();
            actualizarCita.accept(cita);

            Optional<Penalizacion> penalizacion = porLocal
                    ? Optional.empty()
                    : politica.calcularCancelacion(cita, motivo);
            penalizacion.ifPresent(this::registrarYCobrarPenalizacion);
            return new ResultadoCambio(cita, penalizacion);
        });

        publicador.notificar(new EventoCita(
                TipoEvento.CANCELADA,
                resultado.cita().getId(),
                resultado.cita().getCliente(),
                porLocal,
                motivo));
        return resultado.penalizacion();
    }

    @Override
    public Optional<Penalizacion> confirmarInasistencia(long idCita, String motivo) {
        ResultadoCambio resultado = transaccion.ejecutar(() -> {
            Cita cita = obtenerCitaExistente(idCita);
            cita.marcarNoAsistido();
            actualizarCita.accept(cita);

            Optional<Penalizacion> penalizacion = politica.calcularInasistencia(cita, motivo);
            penalizacion.ifPresent(this::registrarYCobrarPenalizacion);
            return new ResultadoCambio(cita, penalizacion);
        });

        publicador.notificar(new EventoCita(
                TipoEvento.NO_ASISTIDA,
                resultado.cita().getId(),
                resultado.cita().getCliente(),
                true,
                motivo));
        return resultado.penalizacion();
    }

    private void registrarYCobrarPenalizacion(Penalizacion penalizacion) {
        guardarPenalizacion.accept(penalizacion);
        servicioCobros.cobrarPenalizacion(penalizacion);
        if (penalizacion.getId() > 0) {
            actualizarPenalizacion.accept(penalizacion);
        }
    }

    private Cita obtenerCitaExistente(long idCita) {
        return buscarCita.apply(idCita)
                .orElseThrow(() -> new ReglaNegocioException("La cita indicada no existe."));
    }

    private static CitaPendiente aResumenPendiente(Cita cita) {
        return new CitaPendiente(
                cita.getId(),
                cita.getCliente().getId(),
                cita.getFranja().inicio(),
                cita.getServicio().nombre(),
                cita.getPrecioAplicado().cantidad());
    }

    private record ResultadoCambio(Cita cita, Optional<Penalizacion> penalizacion) {
    }
}
