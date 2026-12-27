package es.unileon.noghost.control;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.ConfiguracionSistema;
import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.GestorConexiones;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.persistencia.CitaDAO;
import es.unileon.noghost.persistencia.ConsentimientoDAO;
import es.unileon.noghost.persistencia.UsuarioDAO;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.reservas.ClienteBloqueadoException;
import es.unileon.noghost.reservas.EventoCita;
import es.unileon.noghost.reservas.PublicadorEventos;
import es.unileon.noghost.reservas.TipoEvento;
import es.unileon.noghost.reservas.ValidadorInasistencias;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.ConsentimientoRGPD;
import es.unileon.noghost.usuarios.Empleado;
import es.unileon.noghost.usuarios.RegistroAuditoria;
import es.unileon.noghost.usuarios.ServicioAuditoria;
import es.unileon.noghost.usuarios.SesionUsuario;
import es.unileon.noghost.usuarios.Usuario;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.ToIntFunction;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Reserva que el empleado registra para un cliente que llama o acude al local (RF-42, CU-42).
 *
 * <ol>
 *   <li>{@link #buscarCliente}: el cliente se identifica solo por su teléfono (pasos 2-3).</li>
 *   <li>{@link #darDeAlta}: si no existe, se crea su ficha sin correo ni contraseña, con su
 *       consentimiento verbal (3a, CU-41). Podrá completarla registrándose (CU-06 4c).</li>
 *   <li>{@link #iniciarReserva}: con {@value #LIMITE_INASISTENCIAS} o más inasistencias se rechaza
 *       y queda en la auditoría (4a). Se comprueba siempre antes de enseñar los horarios; al
 *       confirmar, {@link ValidadorInasistencias} lo vuelve a comprobar en la cadena.</li>
 *   <li>Servicio, día, hora y {@link #confirmar}: los hace el {@link ControladorReservas} de la
 *       reserva normal (Builder y cadena de validadores), sin duplicar nada (pasos 5-9).</li>
 * </ol>
 *
 * <p>Al confirmar se publica {@link TipoEvento#CREADA} (Observer), así que la auditoría la apunta
 * sin que este controlador la llame.
 */
public class ControladorReservaPresencial {

    private static final Logger LOG = Logger.getLogger(ControladorReservaPresencial.class.getName());

    /** A partir de cuántas inasistencias no se puede reservar (RF-42). */
    public static final int LIMITE_INASISTENCIAS = ValidadorInasistencias.LIMITE;

    /** Permiso del rol que lo puede usar (tabla {@code rol_permiso}). */
    static final String PERMISO = "RESERVA_PRESENCIAL";

    static final String SIN_PERMISO = "Solo el personal del local puede registrar reservas.";
    static final String CANAL_NO_VALIDO = "Indica si el cliente está en el local o ha llamado.";
    static final String TELEFONO_NO_VALIDO =
            "El teléfono debe tener 9 cifras y empezar por 6, 7, 8 o 9.";
    static final String NO_ES_CLIENTE = "Ese teléfono es de una cuenta del personal, no de un cliente.";
    static final String TELEFONO_OCUPADO = "Ya hay un cliente con ese teléfono. Búscalo.";
    static final String FALTA_NOMBRE = "Escribe el nombre del cliente.";
    static final String FALTAN_APELLIDOS = "Escribe los apellidos del cliente.";
    static final String SIN_CONSENTIMIENTO = "Sin el consentimiento del cliente no podemos guardar "
            + "sus datos. Léele las condiciones de privacidad y marca que las acepta.";
    static final String SIN_CLIENTE = "Primero busca o da de alta al cliente.";

    /** Tipos de acción en la auditoría. */
    static final String ALTA_CLIENTE = "ALTA_CLIENTE";
    static final String RESERVA_RECHAZADA = "RESERVA_RECHAZADA";

    private static final Pattern TELEFONO = Pattern.compile("[6789]\\d{8}");

    /** Cuántas citas en estado «No asistido» tiene un cliente. */
    @FunctionalInterface
    interface ContadorInasistencias {
        int contar(long idCliente);
    }

    private final UsuarioDAO usuarioDAO;
    private final ConsentimientoDAO consentimientoDAO;
    private final ContadorInasistencias inasistencias;
    private final ControladorReservas reservas;
    private final PublicadorEventos publicador;
    private final SesionUsuario sesion;
    private final ServicioAuditoria auditoria;
    private final ControladorRegistro.Transaccion transaccion;
    private final Clock reloj;
    private final boolean pagoActivo;

    private Cliente cliente;

    public ControladorReservaPresencial() {
        this(new UsuarioDAO(), new ConsentimientoDAO(), contarEn(new CitaDAO()),
                new ControladorReservas(), PublicadorEventos.getInstancia(),
                SesionUsuario.getInstancia(), ServicioAuditoria.getInstancia(),
                GestorConexiones.getInstancia()::enTransaccion, Clock.systemDefaultZone(),
                !"off".equals(ConfiguracionSistema.getInstancia().get("PAYMENT_MODE", "off")));
    }

    /** Para los tests: DAO falsos, reserva sin BD, transacción directa y un reloj fijo. */
    ControladorReservaPresencial(UsuarioDAO usuarioDAO, ConsentimientoDAO consentimientoDAO,
            ContadorInasistencias inasistencias, ControladorReservas reservas,
            PublicadorEventos publicador, SesionUsuario sesion, ServicioAuditoria auditoria,
            ControladorRegistro.Transaccion transaccion, Clock reloj, boolean pagoActivo) {
        this.usuarioDAO = Objects.requireNonNull(usuarioDAO, "usuarioDAO");
        this.consentimientoDAO = Objects.requireNonNull(consentimientoDAO, "consentimientoDAO");
        this.inasistencias = Objects.requireNonNull(inasistencias, "inasistencias");
        this.reservas = Objects.requireNonNull(reservas, "reservas");
        this.publicador = Objects.requireNonNull(publicador, "publicador");
        this.sesion = Objects.requireNonNull(sesion, "sesion");
        this.auditoria = Objects.requireNonNull(auditoria, "auditoria");
        this.transaccion = Objects.requireNonNull(transaccion, "transaccion");
        this.reloj = Objects.requireNonNull(reloj, "reloj");
        this.pagoActivo = pagoActivo;
    }

    private static ContadorInasistencias contarEn(CitaDAO citaDAO) {
        ToIntFunction<Cliente> contar = ValidadorInasistencias.contandoEn(citaDAO::deCliente);
        return idCliente -> contar.applyAsInt(clientePorId(idCliente));
    }

    /** {@code CitaDAO.deCliente} solo usa el id. */
    private static Cliente clientePorId(long id) {
        return new Cliente(id, "-", "-", "-", null, false, null, EstadoCuenta.ACTIVA,
                LocalDate.EPOCH, Canal.PRESENCIAL, false);
    }

    /**
     * CU-42 pasos 2-3: busca al cliente por su teléfono y cuenta sus inasistencias.
     *
     * @return vacío si no hay nadie con ese teléfono (entonces se le da de alta, 3a)
     */
    public Optional<FichaCliente> buscarCliente(String telefono) {
        empleadoDeLaSesion();
        String tel = telefonoValido(telefono);
        Optional<Usuario> encontrado = usuarioDAO.buscarPorTelefono(tel);
        if (encontrado.isEmpty()) {
            return Optional.empty();
        }
        if (!(encontrado.get() instanceof Cliente c)) {
            throw new ReglaNegocioException(NO_ES_CLIENTE);
        }
        return Optional.of(new FichaCliente(c, inasistencias.contar(c.getId())));
    }

    /**
     * CU-42 3a: crea la ficha del cliente con su teléfono, sin correo ni contraseña, y su
     * consentimiento en la misma transacción. Queda en la auditoría a nombre del empleado.
     *
     * @param consiente el empleado le ha leído las condiciones y el cliente las acepta (CU-41)
     */
    public FichaCliente darDeAlta(String nombre, String apellidos, String telefono, Canal canal,
            boolean consiente) {
        Empleado empleado = empleadoDeLaSesion();
        comprobarCanal(canal);
        String nom = limpiar(nombre);
        String ape = limpiar(apellidos);
        String tel = telefonoValido(telefono);
        if (nom.isEmpty()) {
            throw new ReglaNegocioException(FALTA_NOMBRE);
        }
        if (ape.isEmpty()) {
            throw new ReglaNegocioException(FALTAN_APELLIDOS);
        }
        if (!consiente) {
            throw new ReglaNegocioException(SIN_CONSENTIMIENTO);
        }

        Cliente nuevo = new Cliente(null, nom, ape, tel, null, false, null, EstadoCuenta.ACTIVA,
                LocalDate.now(reloj), canal, false);
        transaccion.ejecutar(() -> {
            if (usuarioDAO.buscarPorTelefono(tel).isPresent()) {
                throw new ReglaNegocioException(TELEFONO_OCUPADO);
            }
            usuarioDAO.guardar(nuevo);
            consentimientoDAO.guardar(nuevo.getId(),
                    new ConsentimientoRGPD(LocalDateTime.now(reloj), canal, pagoActivo));
            auditoria.registrarCambio(empleado.getId(), ALTA_CLIENTE, "usuario:" + nuevo.getId(),
                    null, "ficha del local (" + canal.name().toLowerCase() + ")", null,
                    RegistroAuditoria.CORRECTO);
        });
        LOG.info(() -> "Ficha de cliente creada en el local: usuario " + nuevo.getId()
                + " por el usuario " + empleado.getId());
        return new FichaCliente(nuevo, 0);
    }

    /**
     * CU-42 paso 4: vuelve a contar las inasistencias (pueden haber cambiado desde la búsqueda) y,
     * si no llega al límite, abre la reserva. Si llega, la rechaza y lo apunta en la auditoría.
     *
     * @throws ClienteBloqueadoException con {@value #LIMITE_INASISTENCIAS} o más inasistencias, o
     *                                   si su cuenta no está activa (4a)
     */
    public void iniciarReserva(FichaCliente ficha, Canal canal) {
        Empleado empleado = empleadoDeLaSesion();
        comprobarCanal(canal);
        Objects.requireNonNull(ficha, "ficha");
        Cliente c = ficha.cliente();
        FichaCliente actual = new FichaCliente(c, inasistencias.contar(c.getId()));
        if (actual.estaBloqueado()) {
            String motivo = c.estaActiva()
                    ? actual.inasistencias() + " inasistencias"
                    : "cuenta " + c.getEstado().name().toLowerCase();
            auditoria.registrarCambio(empleado.getId(), RESERVA_RECHAZADA, "usuario:" + c.getId(),
                    null, null, motivo, RegistroAuditoria.RECHAZADO);
            throw new ClienteBloqueadoException(mensajeBloqueo(actual), actual.inasistencias());
        }
        reservas.iniciarReserva(c, canal);
        reservas.getReservaEnCurso().orElseThrow().registradaPor(empleado);
        this.cliente = c;
    }

    public List<Servicio> listarServicios() {
        return reservas.listarServiciosActivos();
    }

    public List<Empleado> listarProfesionales() {
        return reservas.listarProfesionalesActivos();
    }

    public Servicio seleccionarServicio(long idServicio) {
        clienteEnCurso();
        return reservas.seleccionarServicio(idServicio);
    }

    /** CU-42 paso 6 (CU-29): tramos libres del profesional ese día. */
    public List<FranjaHoraria> seleccionarDia(LocalDate fecha, long idProfesional) {
        clienteEnCurso();
        return reservas.seleccionarDia(fecha, idProfesional);
    }

    public void seleccionarHora(FranjaHoraria franja) {
        clienteEnCurso();
        reservas.seleccionarHora(franja);
    }

    /** Importe que se enseña en el resumen (paso 7). */
    public Dinero calcularPrecio() {
        clienteEnCurso();
        return reservas.calcularPrecioActual();
    }

    /**
     * CU-42 pasos 8-9: vuelve a comprobar el tramo y guarda la cita en estado Pendiente. Después
     * avisa a los observadores (la auditoría, y más adelante los avisos al cliente y la agenda).
     *
     * @throws ReglaNegocioException si otro usuario ha ocupado el tramo mientras tanto (9a)
     */
    public Cita confirmar() {
        empleadoDeLaSesion();
        Cliente c = clienteEnCurso();
        Cita cita = reservas.confirmarReserva();
        this.cliente = null;
        publicador.notificar(new EventoCita(TipoEvento.CREADA, cita.getId(), c, true, null));
        LOG.info(() -> "Reserva presencial " + cita.getCodigo() + " para el usuario " + c.getId());
        return cita;
    }

    /** CU-42 *a: el cliente cambia de idea. No se guarda nada. */
    public void cancelar() {
        reservas.descartarReservaEnCurso();
        this.cliente = null;
    }

    static String mensajeBloqueo(FichaCliente ficha) {
        Cliente c = ficha.cliente();
        if (!c.estaActiva()) {
            return c.getNombreCompleto() + " tiene la cuenta " + c.getEstado().name().toLowerCase()
                    + " y no se le pueden hacer reservas.";
        }
        return c.getNombreCompleto() + " ha faltado a " + ficha.inasistencias()
                + " citas sin avisar. Con " + LIMITE_INASISTENCIAS
                + " o más no se le pueden hacer reservas por ningún canal.";
    }

    private Empleado empleadoDeLaSesion() {
        if (!sesion.estaIniciada() || !sesion.tienePermiso(PERMISO)
                || !(sesion.getUsuario() instanceof Empleado empleado)) {
            throw new ReglaNegocioException(SIN_PERMISO);
        }
        sesion.registrarActividad();
        return empleado;
    }

    private Cliente clienteEnCurso() {
        if (cliente == null) {
            throw new ReglaNegocioException(SIN_CLIENTE);
        }
        return cliente;
    }

    private static void comprobarCanal(Canal canal) {
        if (canal != Canal.PRESENCIAL && canal != Canal.TELEFONICA) {
            throw new ReglaNegocioException(CANAL_NO_VALIDO);
        }
    }

    private static String telefonoValido(String telefono) {
        String tel = ControladorRegistro.normalizarTelefono(telefono);
        if (!TELEFONO.matcher(tel).matches()) {
            throw new ReglaNegocioException(TELEFONO_NO_VALIDO);
        }
        return tel;
    }

    private static String limpiar(String texto) {
        return texto == null ? "" : texto.strip().replaceAll("\\s+", " ");
    }
}
