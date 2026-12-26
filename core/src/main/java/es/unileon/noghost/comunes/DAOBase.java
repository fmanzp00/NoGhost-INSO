package es.unileon.noghost.comunes;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Logger;

/**
 * Base de todos los DAO de NoGhost. Se encarga de lo que se repite en cada consulta:
 *
 * <ul>
 *   <li>pedir la conexión a {@link GestorConexiones} y cerrarla siempre
 *       (try-with-resources), o usar la de la transacción en curso si la hay;</li>
 *   <li>convertir cualquier {@link SQLException} en {@link PersistenciaException}, para que
 *       las capas de arriba no dependan de {@code java.sql}.</li>
 * </ul>
 *
 * <p>Un DAO hijo solo escribe su SQL dentro de {@link #ejecutar(String, OperacionSql)}:
 *
 * <pre>{@code
 * public List<Servicio> listarActivos() {
 *     return ejecutar("listar los servicios activos", conexion -> {
 *         try (PreparedStatement sentencia = conexion.prepareStatement(SQL);
 *              ResultSet filas = sentencia.executeQuery()) {
 *             ...
 *         }
 *     });
 * }
 * }</pre>
 */
public abstract class DAOBase {

    private static final Logger LOG = Logger.getLogger(DAOBase.class.getName());

    private final GestorConexiones gestor;

    /** Usa el {@link GestorConexiones} único. */
    protected DAOBase() {
        this(GestorConexiones.getInstancia());
    }

    /** Solo para los tests de este paquete. */
    DAOBase(GestorConexiones gestor) {
        this.gestor = gestor;
    }

    /**
     * El trabajo con la conexión que hace cada método de un DAO. Puede lanzar
     * {@link SQLException}: {@link DAOBase} la convierte en {@link PersistenciaException}.
     */
    @FunctionalInterface
    protected interface OperacionSql<T> {
        T ejecutar(Connection conexion) throws SQLException;
    }

    /**
     * Ejecuta la operación con una conexión. Si hay una transacción en curso
     * ({@link GestorConexiones#enTransaccion(Runnable)}) usa su conexión y no la cierra; si no,
     * abre una y la cierra al terminar.
     *
     * @param descripcion qué se está haciendo, para el mensaje de error (sin datos personales)
     * @throws PersistenciaException si no se puede conectar o la consulta falla
     */
    protected final <T> T ejecutar(String descripcion, OperacionSql<T> operacion) {
        try {
            Connection enTransaccion = gestor.conexionEnTransaccion();
            if (enTransaccion != null) {
                return operacion.ejecutar(enTransaccion);
            }
            try (Connection conexion = gestor.obtenerConexion()) {
                return operacion.ejecutar(conexion);
            }
        } catch (SQLException e) {
            LOG.warning("Error de base de datos al " + descripcion + " (SQLState "
                    + e.getSQLState() + "): " + e.getMessage());
            throw new PersistenciaException("Error de base de datos al " + descripcion, e);
        }
    }

    /** Dónde conecta (host:puerto/base), sin contraseña, para mensajes al usuario. */
    public String destino() {
        return gestor.destino();
    }
}
