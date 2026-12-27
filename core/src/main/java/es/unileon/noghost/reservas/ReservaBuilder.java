package es.unileon.noghost.reservas;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

/**
 * Patrón Builder: construye una {@link Cita} paso a paso desde la aplicación de escritorio,
 * una reserva presencial o una conversación de Telegram (DCD Figs. 9 y 28).
 */
public class ReservaBuilder {

    private final Cliente cliente;
    private final Canal canal;
    private final Clock reloj;
    private Servicio servicio;
    private Empleado profesional;
    private FranjaHoraria franja;
    private Empleado registradaPor;
    private String codigoPromocion;

    public ReservaBuilder(Cliente cliente, Canal canal) {
        this(cliente, canal, Clock.systemDefaultZone());
    }

    public ReservaBuilder(Cliente cliente, Canal canal, Clock reloj) {
        if (cliente == null) {
            throw new IllegalArgumentException("El cliente de la reserva es obligatorio.");
        }
        if (canal == null) {
            throw new IllegalArgumentException("El canal de la reserva es obligatorio.");
        }
        if (reloj == null) {
            throw new IllegalArgumentException("El reloj no puede ser nulo.");
        }
        this.cliente = cliente;
        this.canal = canal;
        this.reloj = reloj;
    }

    public ReservaBuilder conServicio(Servicio servicio) {
        if (servicio == null) {
            throw new ReglaNegocioException("Debes seleccionar un servicio.");
        }
        if (!servicio.activo()) {
            throw new ReglaNegocioException("El servicio «" + servicio.nombre() + "» no está disponible.");
        }
        this.servicio = servicio;
        return this;
    }

    public ReservaBuilder conProfesional(Empleado profesional) {
        if (profesional == null) {
            throw new ReglaNegocioException("Debes seleccionar un profesional.");
        }
        this.profesional = profesional;
        return this;
    }

    public ReservaBuilder enFranja(FranjaHoraria franja) {
        if (franja == null) {
            throw new ReglaNegocioException("Debes seleccionar una fecha y hora.");
        }
        this.franja = franja;
        return this;
    }

    public ReservaBuilder registradaPor(Empleado empleado) {
        this.registradaPor = empleado;
        return this;
    }

    public Dinero calcularPrecio() {
        if (servicio == null) {
            throw new ReglaNegocioException("Debes seleccionar un servicio antes de calcular el precio.");
        }
        return Dinero.euros(servicio.precio());
    }

    public Cita construir() {
        if (servicio == null) {
            throw new ReglaNegocioException("No se puede crear la reserva sin seleccionar un servicio.");
        }
        if (profesional == null) {
            throw new ReglaNegocioException("No se puede crear la reserva sin seleccionar un profesional.");
        }
        if (franja == null) {
            throw new ReglaNegocioException("No se puede crear la reserva sin seleccionar una franja horaria.");
        }
        if (franja.duracionMinutos() != servicio.duracionMin()) {
            throw new ReglaNegocioException(
                    "La duración de la franja (" + franja.duracionMinutos()
                    + " min) no coincide con la del servicio (" + servicio.duracionMin() + " min).");
        }
        String codigo = generarCodigoUnico();
        return new Cita(
                null,
                codigo,
                cliente,
                servicio,
                profesional,
                franja,
                canal,
                calcularPrecio(),
                registradaPor,
                codigoPromocion,
                LocalDateTime.now(reloj),
                EstadoPendiente.getInstancia(),
                false,
                false);
    }

    public Cliente getCliente() {
        return cliente;
    }

    public Canal getCanal() {
        return canal;
    }

    public Servicio getServicio() {
        return servicio;
    }

    public Empleado getProfesional() {
        return profesional;
    }

    public FranjaHoraria getFranja() {
        return franja;
    }

    public Empleado getRegistradaPor() {
        return registradaPor;
    }

    private static String generarCodigoUnico() {
        return "NG-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
    }
}
