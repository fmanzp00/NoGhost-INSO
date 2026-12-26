package es.unileon.noghost.control;

import es.unileon.noghost.comunes.CifradoClaves;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.persistencia.UsuarioDAO;
import es.unileon.noghost.usuarios.SesionUsuario;
import es.unileon.noghost.usuarios.Usuario;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Iniciar sesión (RF-01, CU-01) y cerrarla (RF-44, CU-44) en la aplicación de escritorio.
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

    /**
     * Hash de una contraseña cualquiera. Si el usuario no existe se compara igualmente con él,
     * para que la respuesta tarde lo mismo y no delate qué correos están registrados.
     */
    private static final String HASH_FICTICIO = CifradoClaves.cifrar("usuario-inexistente");

    private final UsuarioDAO usuarioDAO;
    private final SesionUsuario sesion;

    public ControladorAcceso() {
        this(new UsuarioDAO(), SesionUsuario.getInstancia());
    }

    /** Para los tests: un DAO falso y la sesión que se quiera comprobar. */
    ControladorAcceso(UsuarioDAO usuarioDAO, SesionUsuario sesion) {
        this.usuarioDAO = Objects.requireNonNull(usuarioDAO, "usuarioDAO");
        this.sesion = Objects.requireNonNull(sesion, "sesion");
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
            throw new ReglaNegocioException(CREDENCIALES_INCORRECTAS);
        }
        Usuario usuario = encontrado.get();
        if (!usuario.comprobarClave(clave)) {
            LOG.info(() -> "Inicio de sesión fallido: contraseña incorrecta (usuario "
                    + usuario.getId() + ")");
            throw new ReglaNegocioException(CREDENCIALES_INCORRECTAS);
        }
        if (!usuario.estaActiva()) {
            LOG.info(() -> "Inicio de sesión rechazado: cuenta " + usuario.getEstado()
                    + " (usuario " + usuario.getId() + ")");
            throw new ReglaNegocioException(CUENTA_NO_ACTIVA);
        }

        Set<String> permisos = usuarioDAO.cargarPermisos(usuario.getRol());
        sesion.iniciar(usuario, permisos);
        LOG.info(() -> "Sesión iniciada: usuario " + usuario.getId() + " (" + usuario.getRol()
                + ", " + permisos.size() + " permisos)");
        return usuario;
    }

    /** Cierra la sesión actual. Si no había ninguna, no hace nada. */
    public void cerrarSesion() {
        if (sesion.estaIniciada()) {
            long id = sesion.getUsuario().getId();
            sesion.cerrar();
            LOG.info(() -> "Sesión cerrada: usuario " + id);
        }
    }
}
