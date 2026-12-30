package es.unileon.noghost.control;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.CifradoClaves;
import es.unileon.noghost.comunes.ConfiguracionSistema;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.GestorConexiones;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.persistencia.ConsentimientoDAO;
import es.unileon.noghost.persistencia.UsuarioDAO;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.ConsentimientoRGPD;
import es.unileon.noghost.usuarios.RegistroAuditoria;
import es.unileon.noghost.usuarios.ServicioAuditoria;
import es.unileon.noghost.usuarios.SesionUsuario;
import es.unileon.noghost.usuarios.Usuario;
import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Alta de un cliente desde la aplicación de escritorio (RF-06, CU-06), en dos pasos:
 *
 * <ol>
 *   <li>{@link #comprobar}: formato de los campos y que el correo y el teléfono estén libres
 *       (pasos 1-4). Si el teléfono es de una ficha creada en el local sin contraseña y el
 *       nombre coincide, el alta completará esa ficha (4c).</li>
 *   <li>{@link #registrar}: tras aceptar la privacidad (paso 5, CU-41), guarda el cliente y su
 *       consentimiento en una sola transacción, lo apunta en la auditoría y abre su sesión.</li>
 * </ol>
 *
 * <p>El correo se guarda <b>sin verificar</b>: el código por correo (pasos 6-8) llega con el
 * envío SMTP. Es el camino de CU-06 6a; el cliente lo verificará desde su perfil (RF-46).
 */
public class ControladorRegistro {

    private static final Logger LOG = Logger.getLogger(ControladorRegistro.class.getName());

    static final String FALTA_NOMBRE = "Escribe tu nombre.";
    static final String FALTAN_APELLIDOS = "Escribe tus apellidos.";
    static final String TELEFONO_NO_VALIDO =
            "El teléfono debe tener 9 cifras y empezar por 6, 7, 8 o 9.";
    static final String CORREO_NO_VALIDO = "Escribe un correo válido, por ejemplo ana@correo.es.";
    static final String CLAVE_DEBIL =
            "La contraseña debe tener al menos 8 caracteres, con letras y números.";
    static final String CLAVES_DISTINTAS = "Las dos contraseñas no coinciden.";
    static final String CORREO_OCUPADO =
            "Ya hay una cuenta con ese correo. Inicia sesión con él.";
    static final String TELEFONO_OCUPADO =
            "Ya hay una cuenta con ese teléfono. Inicia sesión con él.";
    static final String FICHA_NO_COINCIDE = "Ese teléfono ya está registrado en el local con otro "
            + "nombre. Pide en el establecimiento que corrijan tus datos.";

    /** Tipo de acción en la auditoría. */
    static final String ALTA_CLIENTE = "ALTA_CLIENTE";

    static final int LONGITUD_MINIMA_CLAVE = 8;
    private static final Pattern TELEFONO = Pattern.compile("[6789]\\d{8}");
    private static final Pattern CORREO =
            Pattern.compile("[^@\\s]+@[^@\\s]+\\.[A-Za-z]{2,}");

    /** Cómo se ejecuta una transacción: en la app, con {@link GestorConexiones}. */
    @FunctionalInterface
    interface Transaccion {
        void ejecutar(Runnable operacion);
    }

    private final UsuarioDAO usuarioDAO;
    private final ConsentimientoDAO consentimientoDAO;
    private final SesionUsuario sesion;
    private final ServicioAuditoria auditoria;
    private final Transaccion transaccion;
    private final Clock reloj;
    private final boolean pagoActivo;

    public ControladorRegistro() {
        this(new UsuarioDAO(), new ConsentimientoDAO(), SesionUsuario.getInstancia(),
                ServicioAuditoria.getInstancia(), GestorConexiones.getInstancia()::enTransaccion,
                Clock.systemDefaultZone(),
                !"off".equals(ConfiguracionSistema.getInstancia().get("PAYMENT_MODE", "off")));
    }

    /** Para los tests: DAO falsos, transacción directa y un reloj fijo. */
    ControladorRegistro(UsuarioDAO usuarioDAO, ConsentimientoDAO consentimientoDAO,
            SesionUsuario sesion, ServicioAuditoria auditoria, Transaccion transaccion,
            Clock reloj, boolean pagoActivo) {
        this.usuarioDAO = Objects.requireNonNull(usuarioDAO, "usuarioDAO");
        this.consentimientoDAO = Objects.requireNonNull(consentimientoDAO, "consentimientoDAO");
        this.sesion = Objects.requireNonNull(sesion, "sesion");
        this.auditoria = Objects.requireNonNull(auditoria, "auditoria");
        this.transaccion = Objects.requireNonNull(transaccion, "transaccion");
        this.reloj = Objects.requireNonNull(reloj, "reloj");
        this.pagoActivo = pagoActivo;
    }

    /**
     * CU-06 pasos 1-4: comprueba los datos sin guardar nada.
     *
     * @param telefono  admite espacios y el prefijo +34
     * @param clave     contraseña escrita; se cifra aquí y no se guarda en ningún sitio
     * @param repeticion la misma contraseña, otra vez
     * @return la solicitud lista para {@link #registrar} cuando acepte la privacidad
     * @throws ReglaNegocioException con el primer campo que falla (4a), o si el correo o el
     *                               teléfono ya tienen cuenta (4b, 4c1)
     */
    public SolicitudRegistro comprobar(String nombre, String apellidos, String telefono,
            String correo, String clave, String repeticion) {
        String nom = limpiar(nombre);
        String ape = limpiar(apellidos);
        String tel = normalizarTelefono(telefono);
        String mail = limpiar(correo).toLowerCase(Locale.ROOT);

        if (nom.isEmpty()) {
            throw new ReglaNegocioException(FALTA_NOMBRE);
        }
        if (ape.isEmpty()) {
            throw new ReglaNegocioException(FALTAN_APELLIDOS);
        }
        if (!TELEFONO.matcher(tel).matches()) {
            throw new ReglaNegocioException(TELEFONO_NO_VALIDO);
        }
        if (!CORREO.matcher(mail).matches()) {
            throw new ReglaNegocioException(CORREO_NO_VALIDO);
        }
        if (!esClaveValida(clave)) {
            throw new ReglaNegocioException(CLAVE_DEBIL);
        }
        if (!clave.equals(repeticion)) {
            throw new ReglaNegocioException(CLAVES_DISTINTAS);
        }

        if (usuarioDAO.buscarPorCorreo(mail).isPresent()) {
            throw new ReglaNegocioException(CORREO_OCUPADO);
        }
        Long idFicha = null;
        Optional<Usuario> conTelefono = usuarioDAO.buscarPorTelefono(tel);
        if (conTelefono.isPresent()) {
            Usuario existente = conTelefono.get();
            if (!(existente instanceof Cliente cliente) || !cliente.esFichaDelLocal()) {
                throw new ReglaNegocioException(TELEFONO_OCUPADO);
            }
            if (!mismaPersona(nom, ape, cliente)) {
                throw new ReglaNegocioException(FICHA_NO_COINCIDE);
            }
            idFicha = cliente.getId();
        }
        return new SolicitudRegistro(nom, ape, tel, mail, CifradoClaves.cifrar(clave), idFicha);
    }

    /**
     * CU-06 pasos 9-10: el cliente ha aceptado la privacidad. Guarda el cliente (o completa su
     * ficha del local) y el consentimiento en la misma transacción, lo apunta en la auditoría
     * y abre su sesión, para que entre directamente.
     */
    public Cliente registrar(SolicitudRegistro solicitud) {
        Objects.requireNonNull(solicitud, "solicitud");
        Cliente[] guardado = new Cliente[1];
        transaccion.ejecutar(() -> {
            Cliente cliente = solicitud.completaFichaDelLocal()
                    ? completarFicha(solicitud)
                    : new Cliente(null, solicitud.nombre(), solicitud.apellidos(),
                            solicitud.telefono(), solicitud.correo(), false,
                            solicitud.hashClave(), EstadoCuenta.ACTIVA, LocalDate.now(reloj),
                            Canal.ESCRITORIO, false);
            usuarioDAO.guardar(cliente);
            consentimientoDAO.guardar(cliente.getId(), new ConsentimientoRGPD(
                    LocalDateTime.now(reloj), Canal.ESCRITORIO, pagoActivo));
            auditoria.registrarCambio(cliente.getId(), ALTA_CLIENTE, "usuario:" + cliente.getId(),
                    null, solicitud.completaFichaDelLocal() ? "ficha del local completada"
                            : "cuenta nueva", null, RegistroAuditoria.CORRECTO);
            guardado[0] = cliente;
        });
        Cliente cliente = guardado[0];
        sesion.iniciar(cliente, usuarioDAO.cargarPermisos(cliente.getRol()));
        LOG.info(() -> "Alta de cliente: usuario " + cliente.getId()
                + (solicitud.completaFichaDelLocal() ? " (ficha del local completada)" : ""));
        return cliente;
    }

    /** {@code true} si las condiciones incluyen el cargo en la tarjeta (módulo de pago activo). */
    public boolean incluyeCondicionesDeCargo() {
        return pagoActivo;
    }

    private Cliente completarFicha(SolicitudRegistro solicitud) {
        Usuario usuario = usuarioDAO.buscarPorId(solicitud.idFichaLocal())
                .orElseThrow(() -> new ReglaNegocioException(TELEFONO_OCUPADO));
        if (!(usuario instanceof Cliente cliente) || !cliente.esFichaDelLocal()) {
            // Alguien la completó mientras este cliente leía las condiciones.
            throw new ReglaNegocioException(TELEFONO_OCUPADO);
        }
        cliente.completarRegistro(solicitud.correo(), solicitud.hashClave());
        return cliente;
    }

    static boolean esClaveValida(String clave) {
        return clave != null && clave.length() >= LONGITUD_MINIMA_CLAVE
                && clave.chars().anyMatch(Character::isLetter)
                && clave.chars().anyMatch(Character::isDigit);
    }

    static String normalizarTelefono(String telefono) {
        String sinEspacios = limpiar(telefono).replaceAll("[\\s.-]", "");
        return sinEspacios.startsWith("+34") ? sinEspacios.substring(3) : sinEspacios;
    }

    /** CU-06 4c: mismo nombre y apellidos, sin contar mayúsculas, tildes ni espacios de más. */
    static boolean mismaPersona(String nombre, String apellidos, Cliente ficha) {
        return comparable(nombre + " " + apellidos)
                .equals(comparable(ficha.getNombre() + " " + ficha.getApellidos()));
    }

    private static String comparable(String texto) {
        String sinTildes = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sinTildes.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
    }

    private static String limpiar(String texto) {
        return texto == null ? "" : texto.strip();
    }
}
