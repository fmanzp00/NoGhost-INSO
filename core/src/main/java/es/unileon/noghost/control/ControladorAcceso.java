package es.unileon.noghost.control;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.CifradoClaves;
import es.unileon.noghost.comunes.ConfiguracionSistema;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.persistencia.ConsentimientoDAO;
import es.unileon.noghost.persistencia.UsuarioDAO;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.ConsentimientoRGPD;
import es.unileon.noghost.usuarios.RegistroAuditoria;
import es.unileon.noghost.usuarios.ServicioAuditoria;
import es.unileon.noghost.usuarios.SesionUsuario;
import es.unileon.noghost.usuarios.Usuario;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Iniciar sesión (RF-01, CU-01), aceptar la privacidad en el primer acceso (RF-41, CU-41) y
 * cerrar la sesión (RF-44, CU-44) en la aplicación de escritorio. Cada inicio de sesión, correcto
 * o fallido, y cada cierre quedan en la auditoría (RF-17).
 *
 * <p>Si algo falla, lanza {@link ReglaNegocioException} con un mensaje pensado para mostrarlo tal
 * cual al usuario. Si la base de datos no responde, sale la {@code PersistenciaException} del DAO.
 */
public class ControladorAcceso {

    private static final Logger LOG = Logger.getLogger(ControladorAcceso.class.getName());

    /** CU-01 3a: el mismo aviso si falla el identificador o la contraseña, sin decir cuál. */
    static final String CREDENCIALES_INCORRECTAS =
            "El correo, el teléfono o la contraseña no son correctos.";
    static final String CUENTA_NO_ACTIVA =
            "Tu cuenta no está activa. Ponte en contacto con el establecimiento.";
    static final String FALTA_IDENTIFICADOR = "Escribe tu correo o tu teléfono.";
    static final String FALTA_CLAVE = "Escribe tu contraseña.";
    static final String SIN_ACEPTAR =
            "Para usar NoGhost tienes que aceptar las condiciones de privacidad.";

    /** Tipos de acción que este controlador deja en la auditoría. */
    static final String INICIO_SESION = "INICIO_SESION";
    static final String CIERRE_SESION = "CIERRE_SESION";

    /**
     * Hash de una contraseña cualquiera. Si el usuario no existe se compara igualmente con él,
     * para que la respuesta tarde lo mismo y no delate qué correos están registrados.
     */
    private static final String HASH_FICTICIO = CifradoClaves.cifrar("usuario-inexistente");

    private final UsuarioDAO usuarioDAO;
    private final ConsentimientoDAO consentimientoDAO;
    private final SesionUsuario sesion;
    private final ServicioAuditoria auditoria;
    private final Clock reloj;
    private final boolean pagoActivo;

    public ControladorAcceso() {
        this(new UsuarioDAO(), new ConsentimientoDAO(), SesionUsuario.getInstancia(),
                ServicioAuditoria.getInstancia(), Clock.systemDefaultZone(),
                !"off".equals(ConfiguracionSistema.getInstancia().get("PAYMENT_MODE", "off")));
    }

    /** Para los tests: DAO falsos, la sesión que se quiera comprobar y un reloj fijo. */
    ControladorAcceso(UsuarioDAO usuarioDAO, ConsentimientoDAO consentimientoDAO,
            SesionUsuario sesion, ServicioAuditoria auditoria, Clock reloj, boolean pagoActivo) {
        this.usuarioDAO = Objects.requireNonNull(usuarioDAO, "usuarioDAO");
        this.consentimientoDAO = Objects.requireNonNull(consentimientoDAO, "consentimientoDAO");
        this.sesion = Objects.requireNonNull(sesion, "sesion");
        this.auditoria = Objects.requireNonNull(auditoria, "auditoria");
        this.reloj = Objects.requireNonNull(reloj, "reloj");
        this.pagoActivo = pagoActivo;
    }

    /**
     * Comprueba las credenciales y, si son correctas y la cuenta está activa, abre la sesión con
     * los permisos del rol.
     *
     * @param identificador correo o teléfono del usuario
     * @param clave         contraseña tal como la ha escrito (nunca se guarda ni se registra)
     * @return el usuario que ha iniciado sesión
     * @throws ReglaNegocioException si falta un dato, las credenciales no son correctas o la
     *                               cuenta no está activa
     */
    public Usuario iniciarSesion(String identificador, String clave) {
        String id = identificador == null ? "" : identificador.strip();
        if (id.isEmpty()) {
            throw new ReglaNegocioException(FALTA_IDENTIFICADOR);
        }
        if (clave == null || clave.isEmpty()) {
            throw new ReglaNegocioException(FALTA_CLAVE);
        }

        Optional<Usuario> encontrado = id.contains("@")
                ? usuarioDAO.buscarPorCorreo(id)
                : usuarioDAO.buscarPorTelefono(id.replace(" ", ""));

        if (encontrado.isEmpty()) {
            CifradoClaves.coincide(clave, HASH_FICTICIO);
            LOG.info(() -> "Inicio de sesión fallido: identificador desconocido");
            accesoRechazado(null, "identificador desconocido");
            throw new ReglaNegocioException(CREDENCIALES_INCORRECTAS);
        }
        Usuario usuario = encontrado.get();
        if (!usuario.comprobarClave(clave)) {
            LOG.info(() -> "Inicio de sesión fallido: contraseña incorrecta (usuario "
                    + usuario.getId() + ")");
            accesoRechazado(usuario.getId(), "contraseña incorrecta");
            throw new ReglaNegocioException(CREDENCIALES_INCORRECTAS);
        }
        if (!usuario.estaActiva()) {
            LOG.info(() -> "Inicio de sesión rechazado: cuenta " + usuario.getEstado()
                    + " (usuario " + usuario.getId() + ")");
            accesoRechazado(usuario.getId(), "cuenta " + usuario.getEstado());
            throw new ReglaNegocioException(CUENTA_NO_ACTIVA);
        }

        Set<String> permisos = usuarioDAO.cargarPermisos(usuario.getRol());
        sesion.iniciar(usuario, permisos);
        LOG.info(() -> "Sesión iniciada: usuario " + usuario.getId() + " (" + usuario.getRol()
                + ", " + permisos.size() + " permisos)");
        auditoria.registrar(INICIO_SESION, "usuario:" + usuario.getId(),
                RegistroAuditoria.CORRECTO);
        return usuario;
    }

    /**
     * {@code true} si el usuario de la sesión es un cliente que todavía no ha aceptado las
     * condiciones de privacidad (RF-41). A empleados y administradores no se les piden.
     */
    public boolean debeAceptarCondiciones() {
        Usuario usuario = sesion.getUsuario();
        return usuario instanceof Cliente && !consentimientoDAO.haAceptado(usuario.getId());
    }

    /** {@code true} si las condiciones incluyen el cargo en la tarjeta (módulo de pago activo). */
    public boolean incluyeCondicionesDeCargo() {
        return pagoActivo;
    }

    /**
     * Guarda que el cliente de la sesión acepta las condiciones, con la fecha y hora exactas.
     *
     * @param aceptadas si ha marcado la casilla de aceptación
     * @throws ReglaNegocioException si no la ha marcado: la aceptación tiene que ser explícita
     */
    public void aceptarCondiciones(boolean aceptadas) {
        Usuario usuario = sesion.getUsuario();
        if (!aceptadas) {
            throw new ReglaNegocioException(SIN_ACEPTAR);
        }
        ConsentimientoRGPD consentimiento =
                new ConsentimientoRGPD(LocalDateTime.now(reloj), Canal.ESCRITORIO, pagoActivo);
        consentimientoDAO.guardar(usuario.getId(), consentimiento);
        LOG.info(() -> "Condiciones de privacidad aceptadas: usuario " + usuario.getId());
    }

    /**
     * Intento de acceso rechazado. No se sabe quién lo intentó (ejecutor desconocido) y nunca se
     * guarda lo que escribió: ni el correo o teléfono, ni la contraseña.
     */
    private void accesoRechazado(Long idCuenta, String motivo) {
        String entidad = idCuenta == null ? "usuario:desconocido" : "usuario:" + idCuenta;
        auditoria.registrarCambio(null, INICIO_SESION, entidad, null, null, motivo,
                RegistroAuditoria.RECHAZADO);
    }

    /** Cierra la sesión actual. Si no había ninguna, no hace nada. */
    public void cerrarSesion() {
        if (sesion.estaIniciada()) {
            long id = sesion.getUsuario().getId();
            auditoria.registrar(CIERRE_SESION, "usuario:" + id, RegistroAuditoria.CORRECTO);
            sesion.cerrar();
            LOG.info(() -> "Sesión cerrada: usuario " + id);
        }
    }
}
