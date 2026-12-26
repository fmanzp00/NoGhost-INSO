package es.unileon.noghost.comunes;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;
import org.mariadb.jdbc.MariaDbDataSource;

/**
 * Da las conexiones a la base de datos MariaDB y gestiona las transacciones.
 *
 * <p><b>Patrón Singleton.</b> Hay un único gestor para toda la aplicación (y otro en el bot,
 * que es otro proceso), que se obtiene con {@link #getInstancia()}. Así todos los DAO usan la
 * misma configuración y la misma fuente de conexiones.
 *
 * <p>Los DAO no lo usan directamente: heredan de {@link DAOBase}, que pide aquí la conexión y
 * la cierra. Un controlador que necesita varias operaciones en una sola transacción (una
 * transacción por contrato) las envuelve en {@link #enTransaccion(Runnable)}.
 */
public final class GestorConexiones {

    private static final Logger LOG = Logger.getLogger(GestorConexiones.class.getName());

    /** Milisegundos máximos para conectar: si la BD no está levantada, fallar rápido. */
    private static final int TIMEOUT_CONEXION_MS = 3000;

    /** La única instancia. Se crea la primera vez que alguien la pide. */
    private static GestorConexiones instancia;

    /**
     * Fuente de conexiones. De momento abre una conexión nueva cada vez; para tener un pool
     * basta con cambiar esta clase por {@code MariaDbPoolDataSource}, sin tocar los DAO.
     */
    private final DataSource pool;

    /** Dónde conecta, sin contraseña, para el log y los mensajes de error. */
    private final String destino;

    /** Conexión de la transacción que está en curso en este hilo, o {@code null}. */
    private final ThreadLocal<Connection> transaccionEnCurso = new ThreadLocal<>();

    /**
     * Solo lo usan {@link #getInstancia()} y los tests de este paquete (p. ej. para apuntar a
     * un puerto donde no hay ninguna base de datos).
     */
    GestorConexiones(ConfiguracionSistema config) {
        String host = config.get("DB_HOST", "localhost");
        String puerto = config.get("DB_PORT", "3306");
        String baseDatos = config.get("DB_NAME", "noghost");
        String usuario = config.get("DB_USER", "noghost");
        this.destino = host + ":" + puerto + "/" + baseDatos;
        try {
            MariaDbDataSource fuente = new MariaDbDataSource(
                    "jdbc:mariadb://" + destino + "?connectTimeout=" + TIMEOUT_CONEXION_MS);
            fuente.setUser(usuario);
            fuente.setPassword(config.get("DB_PASSWORD", ""));
            this.pool = fuente;
        } catch (SQLException e) {
            throw new PersistenciaException("Configuración de la base de datos no válida ("
                    + destino + "): revisa DB_HOST, DB_PORT y DB_NAME en el .env", e);
        }
        LOG.info("Base de datos configurada en " + destino + " (usuario " + usuario + ")");
    }

    /** El gestor único. La primera llamada lo crea con la {@link ConfiguracionSistema}. */
    public static synchronized GestorConexiones getInstancia() {
        if (instancia == null) {
            instancia = new GestorConexiones(ConfiguracionSistema.getInstancia());
        }
        return instancia;
    }

    /**
     * Abre una conexión nueva. Quien la pide debe cerrarla (try-with-resources); los DAO lo
     * hacen a través de {@link DAOBase}.
     *
     * @throws PersistenciaException si no se puede conectar (p. ej. la BD está parada)
     */
    public Connection obtenerConexion() {
        try {
            return pool.getConnection();
        } catch (SQLException e) {
            LOG.warning("No se puede conectar con la base de datos en " + destino + ": "
                    + e.getMessage());
            throw new PersistenciaException(
                    "No se puede conectar con la base de datos en " + destino, e);
        }
    }

    /**
     * Ejecuta varias operaciones de los DAO en una sola transacción: o se guardan todas o
     * ninguna. Si la operación lanza una excepción, se deshace todo (rollback) y la excepción
     * sigue hacia arriba. Si ya hay una transacción en curso en este hilo, se une a ella.
     *
     * <pre>{@code
     * GestorConexiones.getInstancia().enTransaccion(() -> {
     *     citaDAO.insertar(cita);
     *     clienteDAO.actualizarDeuda(cliente);
     * });
     * }</pre>
     *
     * @throws PersistenciaException si la base de datos falla al empezar o confirmar
     */
    public void enTransaccion(Runnable operacion) {
        enTransaccion(() -> {
            operacion.run();
            return null;
        });
    }

    /**
     * Igual que {@link #enTransaccion(Runnable)}, pero devuelve un resultado (p. ej. el id de
     * la cita creada).
     */
    public <T> T enTransaccion(Supplier<T> operacion) {
        if (transaccionEnCurso.get() != null) {
            return operacion.get();
        }
        try (Connection conexion = obtenerConexion()) {
            conexion.setAutoCommit(false);
            transaccionEnCurso.set(conexion);
            try {
                T resultado = operacion.get();
                conexion.commit();
                return resultado;
            } catch (SQLException | RuntimeException | Error e) {
                deshacer(conexion, e);
                throw e;
            } finally {
                transaccionEnCurso.remove();
            }
        } catch (SQLException e) {
            throw new PersistenciaException(
                    "No se pudo completar la transacción en " + destino, e);
        }
    }

    /** Dónde conecta (host:puerto/base), sin usuario ni contraseña. */
    public String destino() {
        return destino;
    }

    /** La conexión de la transacción en curso en este hilo, o {@code null}. Para DAOBase. */
    Connection conexionEnTransaccion() {
        return transaccionEnCurso.get();
    }

    private void deshacer(Connection conexion, Throwable causa) {
        LOG.info("Transacción deshecha (rollback) por " + causa.getClass().getSimpleName());
        try {
            conexion.rollback();
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "Tampoco se pudo deshacer la transacción", e);
            causa.addSuppressed(e);
        }
    }
}
