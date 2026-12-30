package es.unileon.noghost.control;

import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.usuarios.RegistroAuditoria;
import es.unileon.noghost.usuarios.ServicioAuditoria;
import es.unileon.noghost.usuarios.SesionUsuario;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Patrón Proxy (de protección) delante de las operaciones de administración.
 *
 * <p>Tiene la misma interfaz que los objetos reales ({@link OperacionesUsuarios} y
 * {@link OperacionesAdministracion}), así que la
 * vista lo usa sin saber que existe. Antes de cada operación comprueba que hay sesión y que el
 * rol del usuario tiene el permiso. Si no lo tiene, apunta el intento en la auditoría y lanza
 * {@link ReglaNegocioException} sin llegar a llamar al objeto real.
 *
 * <p>Así ninguna operación de administración se queda sin comprobar aunque una pantalla se
 * olvide de esconder el botón, y el objeto real no repite la comprobación en cada método.
 */
public class ProxyAdministracion implements OperacionesUsuarios, OperacionesAdministracion {

    /** Permiso de la tabla {@code permiso} (db/init/10-usuarios.sql) que exige RF-11. */
    static final String USUARIO_GESTIONAR = "USUARIO_GESTIONAR";
    /** Permiso que exige RF-32 (perdonar una penalización por causa mayor). */
    static final String DEUDA_PERDONAR = "DEUDA_PERDONAR";
    static final String SIN_SESION = "Tu sesión ha terminado. Vuelve a iniciar sesión.";
    static final String SIN_PERMISO =
            "No tienes permiso para hacer esto. Solo puede hacerlo un administrador.";
    /** Tipo de acción en la auditoría para los intentos rechazados. */
    static final String ACCESO_DENEGADO = "ACCESO_DENEGADO";

    private final OperacionesUsuarios usuarios;
    private final OperacionesAdministracion administracion;
    private final SesionUsuario sesion;
    private final ServicioAuditoria auditoria;

    public ProxyAdministracion() {
        this(new ControladorUsuarios(), new ControladorAdministracion(),
                SesionUsuario.getInstancia(), ServicioAuditoria.getInstancia());
    }

    /** Para los tests: objetos reales falsos y una auditoría en memoria. */
    ProxyAdministracion(OperacionesUsuarios usuarios, OperacionesAdministracion administracion,
            SesionUsuario sesion, ServicioAuditoria auditoria) {
        this.usuarios = Objects.requireNonNull(usuarios, "usuarios");
        this.administracion = Objects.requireNonNull(administracion, "administracion");
        this.sesion = Objects.requireNonNull(sesion, "sesion");
        this.auditoria = Objects.requireNonNull(auditoria, "auditoria");
    }

    @Override
    public List<FichaUsuario> listar(String filtro) {
        return conPermiso(USUARIO_GESTIONAR, "listar usuarios", () -> usuarios.listar(filtro));
    }

    @Override
    public FichaUsuario detalle(long idUsuario) {
        return conPermiso(USUARIO_GESTIONAR, "usuario:" + idUsuario,
                () -> usuarios.detalle(idUsuario));
    }

    @Override
    public AltaUsuario crear(DatosUsuario datos) {
        return conPermiso(USUARIO_GESTIONAR, "alta de usuario", () -> usuarios.crear(datos));
    }

    @Override
    public FichaUsuario editar(long idUsuario, DatosUsuario datos) {
        return conPermiso(USUARIO_GESTIONAR, "usuario:" + idUsuario,
                () -> usuarios.editar(idUsuario, datos));
    }

    @Override
    public FichaUsuario darDeBaja(long idUsuario) {
        return conPermiso(USUARIO_GESTIONAR, "usuario:" + idUsuario,
                () -> usuarios.darDeBaja(idUsuario));
    }

    @Override
    public Cita perdonar(long idCita, String justificacion) {
        return conPermiso(DEUDA_PERDONAR, "cita:" + idCita,
                () -> administracion.perdonar(idCita, justificacion));
    }

    /** {@code true} si el usuario de la sesión puede gestionar usuarios (para mostrar el botón). */
    public boolean puedeGestionarUsuarios() {
        return sesion.estaIniciada() && sesion.tienePermiso(USUARIO_GESTIONAR);
    }

    /** Comprueba el permiso y, solo si lo tiene, deja pasar la llamada al objeto real. */
    private <T> T conPermiso(String permiso, String entidad, Supplier<T> operacion) {
        comprobarPermiso(permiso, entidad);
        sesion.registrarActividad();
        return operacion.get();
    }

    private void comprobarPermiso(String permiso, String entidad) {
        if (!sesion.estaIniciada()) {
            auditoria.registrarCambio(null, ACCESO_DENEGADO, entidad, null, null,
                    "sin sesión; hace falta " + permiso, RegistroAuditoria.RECHAZADO);
            throw new ReglaNegocioException(SIN_SESION);
        }
        if (!sesion.tienePermiso(permiso)) {
            auditoria.registrarCambio(sesion.getUsuario().getId(), ACCESO_DENEGADO, entidad,
                    null, null, "falta el permiso " + permiso, RegistroAuditoria.RECHAZADO);
            throw new ReglaNegocioException(SIN_PERMISO);
        }
    }
}
