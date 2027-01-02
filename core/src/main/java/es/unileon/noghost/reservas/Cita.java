package es.unileon.noghost.reservas;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Cita reservada por un {@link Cliente} para recibir un {@link Servicio} con un {@link Empleado}
 * en una {@link FranjaHoraria} determinada (DCD Fig. 7).
 */
public class Cita {

    private Long id;
    private final String codigo;
    private final Cliente cliente;
    private final Servicio servicio;
    private Empleado profesional;
    private FranjaHoraria franja;
    private final Canal canal;
    private final Dinero precioAplicado;
    private final Empleado registradaPor;
    private final String codigoPromocion;
    private final LocalDateTime fechaCreacion;
    private EstadoCita estado;
    private boolean avisada24h;
    private boolean avisada1h;

    public Cita(
            Long id,
            String codigo,
            Cliente cliente,
            Servicio servicio,
            Empleado profesional,
            FranjaHoraria franja,
            Canal canal,
            Dinero precioAplicado,
            Empleado registradaPor,
            String codigoPromocion,
            LocalDateTime fechaCreacion,
            EstadoCita estado,
            boolean avisada24h,
            boolean avisada1h) {
        if (codigo == null || codigo.isBlank()) {
            throw new IllegalArgumentException("El código de la cita es obligatorio.");
        }
        if (cliente == null) {
            throw new IllegalArgumentException("El cliente de la cita es obligatorio.");
        }
        if (servicio == null) {
            throw new IllegalArgumentException("El servicio de la cita es obligatorio.");
        }
        if (profesional == null) {
            throw new IllegalArgumentException("El profesional de la cita es obligatorio.");
        }
        if (franja == null) {
            throw new IllegalArgumentException("La franja horaria de la cita es obligatoria.");
        }
        if (canal == null) {
            throw new IllegalArgumentException("El canal de la cita es obligatorio.");
        }
        if (precioAplicado == null || precioAplicado.esNegativo()) {
            throw new IllegalArgumentException("El precio aplicado a la cita no puede ser nulo ni negativo.");
        }
        if (fechaCreacion == null) {
            throw new IllegalArgumentException("La fecha de creación de la cita es obligatoria.");
        }
        if (estado == null) {
            throw new IllegalArgumentException("El estado de la cita es obligatorio.");
        }
        this.id = id;
        this.codigo = codigo.strip();
        this.cliente = cliente;
        this.servicio = servicio;
        this.profesional = profesional;
        this.franja = franja;
        this.canal = canal;
        this.precioAplicado = precioAplicado;
        this.registradaPor = registradaPor;
        this.codigoPromocion = (codigoPromocion == null || codigoPromocion.isBlank())
                ? null
                : codigoPromocion.strip();
        this.fechaCreacion = fechaCreacion;
        this.estado = estado;
        this.avisada24h = avisada24h;
        this.avisada1h = avisada1h;
    }

    /** Lo asigna el DAO al insertar la cita por primera vez. */
    public void asignarId(long nuevoId) {
        if (id != null) {
            throw new IllegalStateException("La cita ya tiene asignado el id " + id + ".");
        }
        this.id = nuevoId;
    }

    /** Visibilidad de paquete para que solo los estados cambien el estado (DCD Fig. 7). */
    void cambiarEstado(EstadoCita nuevoEstado) {
        if (nuevoEstado == null) {
            throw new IllegalArgumentException("El nuevo estado de la cita no puede ser nulo.");
        }
        this.estado = nuevoEstado;
    }

    /** Visibilidad de paquete para que solo el estado Pendiente reprograme la cita (RF-35). */
    void reprogramar(Empleado nuevoProfesional, FranjaHoraria nuevaFranja) {
        if (nuevoProfesional == null) {
            throw new IllegalArgumentException("El nuevo profesional de la cita es obligatorio.");
        }
        if (nuevaFranja == null) {
            throw new IllegalArgumentException("La nueva franja horaria de la cita es obligatoria.");
        }
        this.profesional = nuevoProfesional;
        this.franja = nuevaFranja;
        this.avisada24h = false;
        this.avisada1h = false;
    }

    /** Delega la cancelación en el estado actual (patrón State). */
    public void cancelar() {
        estado.cancelar(this);
    }

    /** Delega el marcado de inasistencia en el estado actual (patrón State). */
    public void marcarNoAsistido() {
        estado.marcarNoAsistido(this);
    }

    /** Delega la finalización de la cita en el estado actual (patrón State). */
    public void completar() {
        estado.completar(this);
    }

    /** Delega el perdón por causa mayor en el estado actual (patrón State). */
    public void perdonar() {
        estado.perdonar(this);
    }

    /** Delega la validación/transición de cobro en el estado actual (patrón State). */
    public void cobrar() {
        estado.cobrar(this);
    }

    /** Delega la modificación de profesional y franja en el estado actual (patrón State, RF-35). */
    public void modificar(Empleado nuevoProfesional, FranjaHoraria nuevaFranja) {
        estado.modificar(this, nuevoProfesional, nuevaFranja);
    }

    /** Indica si la cita se puede cancelar en su estado actual. */
    public boolean permiteCancelar() {
        return estado.permiteCancelar();
    }

    /** Indica si la cita se puede modificar en su estado actual. */
    public boolean permiteModificar() {
        return estado.permiteModificar();
    }

    /** Horas completas que faltan desde el instante actual del reloj hasta el inicio de la cita. */
    public long horasHastaInicio(Clock reloj) {
        if (reloj == null) {
            throw new IllegalArgumentException("El reloj no puede ser nulo.");
        }
        return franja.horasDesde(LocalDateTime.now(reloj));
    }

    /** Indica si la cita ocupa hueco activo (no está cancelada). */
    public boolean ocupaHueco() {
        return estado != EstadoCancelada.getInstancia()
                && estado != EstadoCanceladaSinCargo.getInstancia();
    }

    public Long getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public Cliente getCliente() {
        return cliente;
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

    public Canal getCanal() {
        return canal;
    }

    public Dinero getPrecioAplicado() {
        return precioAplicado;
    }

    public Empleado getRegistradaPor() {
        return registradaPor;
    }

    public String getCodigoPromocion() {
        return codigoPromocion;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }

    public EstadoCita getEstado() {
        return estado;
    }

    public boolean isAvisada24h() {
        return avisada24h;
    }

    public void setAvisada24h(boolean avisada24h) {
        this.avisada24h = avisada24h;
    }

    public boolean isAvisada1h() {
        return avisada1h;
    }

    public void setAvisada1h(boolean avisada1h) {
        this.avisada1h = avisada1h;
    }
}
