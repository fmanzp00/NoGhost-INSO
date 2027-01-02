package es.unileon.noghost.control;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.persistencia.CitaDAO;
import es.unileon.noghost.persistencia.DisponibilidadDAO;
import es.unileon.noghost.persistencia.ServicioDAO;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.reservas.EventoCita;
import es.unileon.noghost.reservas.GestorDisponibilidad;
import es.unileon.noghost.reservas.PublicadorEventos;
import es.unileon.noghost.reservas.ReservaBuilder;
import es.unileon.noghost.reservas.TipoEvento;
import es.unileon.noghost.reservas.ValidadorAforo;
import es.unileon.noghost.reservas.ValidadorAntelacion;
import es.unileon.noghost.reservas.ValidadorInasistencias;
import es.unileon.noghost.reservas.ValidadorReserva;
import es.unileon.noghost.reservas.ValidadorTurno;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.LongFunction;
import java.util.function.Supplier;

/**
 * Controlador GRASP del flujo de reserva de citas y consulta de citas propias (RF-43, CU-43;
 * reutilizado por Telegram en RF-07, DCD Fig. 19 y Colaboración Fig. 2).
 */
public class ControladorReservas {

    /** Costura funcional para probar el registro atómico sin base de datos. */
    @FunctionalInterface
    public interface GuardadoCita {
        boolean insertarSiHayAforo(Cita cita, int aforo);
    }

    private final GestorDisponibilidad disponibilidad;
    private final ValidadorReserva validadores;
    private final Supplier<List<Servicio>> proveedorServicios;
    private final Supplier<List<Empleado>> proveedorProfesionales;
    private final GuardadoCita guardadoCita;
    private final GuardadoCita modificacionCita;
    private final LongFunction<Optional<Cita>> buscarCita;
    private final Function<Cliente, List<Cita>> consultaCitasCliente;
    private final PublicadorEventos publicador;
    private final Clock reloj;

    private ReservaBuilder builder;

    public ControladorReservas() {
        this(new CitaDAO(), new ServicioDAO(), Clock.systemDefaultZone());
    }

    private ControladorReservas(CitaDAO citaDAO, ServicioDAO servicioDAO, Clock reloj) {
        this(
                citaDAO,
                new DisponibilidadDAO(citaDAO),
                servicioDAO,
                reloj);
    }

    private ControladorReservas(
            CitaDAO citaDAO,
            DisponibilidadDAO disponibilidadDAO,
            ServicioDAO servicioDAO,
            Clock reloj) {
        this(
                new GestorDisponibilidad(disponibilidadDAO),
                crearCadenaPorDefecto(new GestorDisponibilidad(disponibilidadDAO), citaDAO),
                () -> {
                    try {
                        return servicioDAO.listarActivos();
                    } catch (RuntimeException e) {
                        throw e;
                    }
                },
                disponibilidadDAO::listarProfesionalesActivos,
                citaDAO::insertarSiHayAforo,
                citaDAO::modificarSiHayAforo,
                citaDAO::buscar,
                citaDAO::deCliente,
                PublicadorEventos.getInstancia(),
                reloj);
    }

    public ControladorReservas(
            GestorDisponibilidad disponibilidad,
            ValidadorReserva validadores,
            Supplier<List<Servicio>> proveedorServicios,
            Supplier<List<Empleado>> proveedorProfesionales,
            GuardadoCita guardadoCita,
            Function<Cliente, List<Cita>> consultaCitasCliente,
            Clock reloj) {
        this(
                disponibilidad,
                validadores,
                proveedorServicios,
                proveedorProfesionales,
                guardadoCita,
                (cita, aforo) -> true,
                id -> Optional.empty(),
                consultaCitasCliente,
                new PublicadorEventos(),
                reloj);
    }

    public ControladorReservas(
            GestorDisponibilidad disponibilidad,
            ValidadorReserva validadores,
            Supplier<List<Servicio>> proveedorServicios,
            Supplier<List<Empleado>> proveedorProfesionales,
            GuardadoCita guardadoCita,
            Function<Cliente, List<Cita>> consultaCitasCliente,
            PublicadorEventos publicador,
            Clock reloj) {
        this(
                disponibilidad,
                validadores,
                proveedorServicios,
                proveedorProfesionales,
                guardadoCita,
                (cita, aforo) -> true,
                id -> Optional.empty(),
                consultaCitasCliente,
                publicador,
                reloj);
    }

    public ControladorReservas(
            GestorDisponibilidad disponibilidad,
            ValidadorReserva validadores,
            Supplier<List<Servicio>> proveedorServicios,
            Supplier<List<Empleado>> proveedorProfesionales,
            GuardadoCita guardadoCita,
            GuardadoCita modificacionCita,
            LongFunction<Optional<Cita>> buscarCita,
            Function<Cliente, List<Cita>> consultaCitasCliente,
            PublicadorEventos publicador,
            Clock reloj) {
        this.disponibilidad = Objects.requireNonNull(disponibilidad, "disponibilidad");
        this.validadores = Objects.requireNonNull(validadores, "validadores");
        this.proveedorServicios = Objects.requireNonNull(proveedorServicios, "proveedorServicios");
        this.proveedorProfesionales = Objects.requireNonNull(proveedorProfesionales, "proveedorProfesionales");
        this.guardadoCita = Objects.requireNonNull(guardadoCita, "guardadoCita");
        this.modificacionCita = Objects.requireNonNull(modificacionCita, "modificacionCita");
        this.buscarCita = Objects.requireNonNull(buscarCita, "buscarCita");
        this.consultaCitasCliente = Objects.requireNonNull(consultaCitasCliente, "consultaCitasCliente");
        this.publicador = Objects.requireNonNull(publicador, "publicador");
        this.reloj = Objects.requireNonNull(reloj, "reloj");
    }

    /** Inasistencias (RF-42) -> turno -> aforo. */
    private static ValidadorReserva crearCadenaPorDefecto(GestorDisponibilidad disponibilidad,
            CitaDAO citaDAO) {
        ValidadorInasistencias inasistencias = new ValidadorInasistencias(
                ValidadorInasistencias.contandoEn(citaDAO::deCliente));
        inasistencias.enlazar(new ValidadorTurno(disponibilidad))
                .enlazar(new ValidadorAforo(disponibilidad));
        return inasistencias;
    }

    public void iniciarReserva(Cliente cliente, Canal canal) {
        if (cliente == null) {
            throw new ReglaNegocioException("Debes iniciar sesión como cliente para reservar una cita.");
        }
        if (!cliente.estaActiva()) {
            throw new ReglaNegocioException("Tu cuenta no está activa para realizar reservas.");
        }
        if (canal == null) {
            throw new IllegalArgumentException("El canal de la reserva es obligatorio.");
        }
        this.builder = new ReservaBuilder(cliente, canal, reloj);
    }

    public List<Servicio> listarServiciosActivos() {
        return proveedorServicios.get();
    }

    public List<Empleado> listarProfesionalesActivos() {
        return proveedorProfesionales.get();
    }

    public Servicio seleccionarServicio(long idServicio) {
        comprobarReservaIniciada();
        Servicio elegido = listarServiciosActivos().stream()
                .filter(s -> s.id() == idServicio && s.activo())
                .findFirst()
                .orElseThrow(() -> new ReglaNegocioException("El servicio seleccionado no está disponible."));
        builder.conServicio(elegido);
        return elegido;
    }

    public List<FranjaHoraria> seleccionarDia(LocalDate fecha, long idEmpleado) {
        comprobarReservaIniciada();
        if (builder.getServicio() == null) {
            throw new ReglaNegocioException("Primero debes elegir un servicio.");
        }
        if (fecha == null) {
            throw new ReglaNegocioException("Debes elegir una fecha.");
        }
        if (fecha.isBefore(LocalDate.now(reloj))) {
            throw new ReglaNegocioException("No se puede reservar en una fecha pasada.");
        }
        Empleado profesional = listarProfesionalesActivos().stream()
                .filter(e -> e.getId() != null && e.getId() == idEmpleado && e.estaActiva())
                .findFirst()
                .orElseThrow(() -> new ReglaNegocioException("El profesional seleccionado no está disponible."));
        builder.conProfesional(profesional);

        LocalDateTime ahora = LocalDateTime.now(reloj);
        return disponibilidad.huecosLibres(builder.getServicio(), fecha, profesional).stream()
                .filter(franja -> !franja.inicio().isBefore(ahora))
                .toList();
    }

    public void seleccionarHora(FranjaHoraria franja) {
        comprobarReservaIniciada();
        if (franja == null) {
            throw new ReglaNegocioException("Debes elegir una hora disponible.");
        }
        if (franja.inicio().isBefore(LocalDateTime.now(reloj))) {
            throw new ReglaNegocioException("No se puede reservar una hora que ya ha pasado.");
        }
        builder.enFranja(franja);
    }

    public Dinero calcularPrecioActual() {
        comprobarReservaIniciada();
        return builder.calcularPrecio();
    }

    /** Indica si la franja elegida empieza dentro de menos de 24 horas (aviso CU-43 9a). */
    public boolean faltaMenosDe24Horas(FranjaHoraria franja) {
        if (franja == null) {
            return false;
        }
        return franja.horasDesde(LocalDateTime.now(reloj)) < 24;
    }

    public Optional<ReservaBuilder> getReservaEnCurso() {
        return Optional.ofNullable(builder);
    }

    public void descartarReservaEnCurso() {
        this.builder = null;
    }

    public Cita confirmarReserva() {
        comprobarReservaIniciada();
        FranjaHoraria franja = builder.getFranja();
        if (franja != null && franja.inicio().isBefore(LocalDateTime.now(reloj))) {
            throw new ReglaNegocioException("La hora seleccionada ya ha pasado.");
        }
        validadores.validar(builder);
        Cita cita = builder.construir();
        if (!guardadoCita.insertarSiHayAforo(cita, disponibilidad.getAforo())) {
            throw new ReglaNegocioException(
                    "La hora elegida acaba de ocuparse. Por favor, selecciona otro tramo disponible.");
        }
        this.builder = null;
        if (cita.getId() != null) {
            boolean porLocal = cita.getRegistradaPor() != null;
            publicador.notificar(new EventoCita(
                    TipoEvento.CREADA, cita.getId(), cita.getCliente(), porLocal, null));
        }
        return cita;
    }

    public List<Cita> verMisCitas(Cliente cliente) {
        if (cliente == null || cliente.getId() == null) {
            throw new ReglaNegocioException("No se ha podido identificar al cliente.");
        }
        return consultaCitasCliente.apply(cliente);
    }

    /**
     * Consulta los huecos libres para reprogramar una cita pendiente manteniendo su servicio
     * y excluyendo el propio hueco actual de la cita (RF-35, CU-35).
     */
    public List<FranjaHoraria> huecosParaModificar(long idCita, LocalDate fecha, long idProfesional) {
        Cita cita = obtenerCitaModificable(idCita);
        if (cita.horasHastaInicio(reloj) < ValidadorAntelacion.HORAS_MINIMAS) {
            throw new ReglaNegocioException(
                    "Solo se puede modificar una cita con al menos "
                            + ValidadorAntelacion.HORAS_MINIMAS + " horas de antelación.");
        }
        if (fecha == null) {
            throw new ReglaNegocioException("Debes elegir una fecha.");
        }
        if (fecha.isBefore(LocalDate.now(reloj))) {
            throw new ReglaNegocioException("No se puede mover la cita a una fecha pasada.");
        }
        Empleado profesional = buscarProfesionalActivo(idProfesional);
        LocalDateTime ahora = LocalDateTime.now(reloj);
        return disponibilidad.huecosLibres(cita.getServicio(), fecha, profesional, cita.getId()).stream()
                .filter(franja -> !franja.inicio().isBefore(ahora))
                .toList();
    }

    /**
     * Modifica profesional, fecha y hora de una cita pendiente manteniendo el servicio y el precio,
     * validando antelación (>= 24 h), turno y aforo, y guardando el cambio en una única transacción
     * (RF-35, CU-35).
     */
    public Cita modificarCita(long idCita, long idNuevoProfesional, FranjaHoraria nuevaFranja) {
        if (nuevaFranja == null) {
            throw new ReglaNegocioException("Debes elegir una nueva hora disponible.");
        }
        Cita cita = obtenerCitaModificable(idCita);
        Empleado nuevoProfesional = buscarProfesionalActivo(idNuevoProfesional);
        if (nuevaFranja.duracionMinutos() != cita.getServicio().duracionMin()) {
            throw new ReglaNegocioException(
                    "La nueva franja debe respetar la duración del servicio reservado ("
                            + cita.getServicio().duracionMin() + " min).");
        }

        ReservaBuilder propuesta = new ReservaBuilder(cita.getCliente(), cita.getCanal(), reloj)
                .conServicio(cita.getServicio())
                .conProfesional(nuevoProfesional)
                .enFranja(nuevaFranja);

        ValidadorReserva cadenaModificacion = new ValidadorAntelacion(reloj, cita.getFranja());
        cadenaModificacion
                .enlazar(new ValidadorTurno(disponibilidad))
                .enlazar(new ValidadorAforo(disponibilidad, cita.getId()));
        cadenaModificacion.validar(propuesta);

        cita.modificar(nuevoProfesional, nuevaFranja);
        if (!modificacionCita.insertarSiHayAforo(cita, disponibilidad.getAforo())) {
            throw new ReglaNegocioException(
                    "La hora elegida acaba de ocuparse. Por favor, selecciona otro tramo disponible.");
        }
        publicador.notificar(new EventoCita(
                TipoEvento.MODIFICADA, cita.getId(), cita.getCliente(), false, null));
        return cita;
    }

    private Cita obtenerCitaModificable(long idCita) {
        Cita cita = buscarCita.apply(idCita)
                .orElseThrow(() -> new ReglaNegocioException("La cita indicada no existe."));
        if (!cita.permiteModificar()) {
            throw new ReglaNegocioException(
                    "No se puede modificar una cita en estado «" + cita.getEstado().getNombre() + "».");
        }
        return cita;
    }

    private Empleado buscarProfesionalActivo(long idProfesional) {
        return listarProfesionalesActivos().stream()
                .filter(e -> e.getId() != null && e.getId() == idProfesional && e.estaActiva())
                .findFirst()
                .orElseThrow(() -> new ReglaNegocioException("El profesional seleccionado no está disponible."));
    }

    private void comprobarReservaIniciada() {
        if (builder == null) {
            throw new ReglaNegocioException("No hay ninguna reserva en curso.");
        }
    }
}
