package es.unileon.noghost.persistencia;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.config.Configuracion;
import es.unileon.noghost.negocio.Servicio;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * DAO de la agenda: por ahora, el catálogo de servicios (tabla {@code servicio}).
 *
 * <p>Crear el objeto no conecta con la base de datos; cada operación abre su conexión.
 */
// TODO(PT0.J): heredar de DAOBase y usar GestorConexiones cuando entre en main.
public class AgendaDAO {

    private static final String SQL_LISTAR_SERVICIOS =
            "SELECT id, nombre, descripcion, duracion_min, precio, activo "
            + "FROM servicio ORDER BY nombre";

    private static final String SQL_INSERTAR_SERVICIO =
            "INSERT INTO servicio (nombre, descripcion, duracion_min, precio, activo) "
            + "VALUES (?, ?, ?, ?, ?)";

    private static final String SQL_BUSCAR_SERVICIO =
            "SELECT id, nombre, descripcion, duracion_min, precio, activo "
            + "FROM servicio WHERE id = ?";

    private static final String SQL_ACTUALIZAR_SERVICIO =
            "UPDATE servicio SET nombre = ?, descripcion = ?, duracion_min = ?, precio = ?, "
            + "activo = ? WHERE id = ?";

    /** Milisegundos máximos para conectar: si la BD no está levantada, fallar rápido. */
    private static final int TIMEOUT_CONEXION_MS = 3000;

    private final String host;
    private final String puerto;
    private final String baseDatos;
    private final String usuario;
    private final String contrasena;

    /** DAO con la configuración del entorno o del {@code .env}. */
    public AgendaDAO() {
        this(Configuracion.cargar());
    }

    /** DAO con la configuración indicada. */
    public AgendaDAO(Configuracion config) {
        this.host = config.get("DB_HOST", "localhost");
        this.puerto = config.get("DB_PORT", "3306");
        this.baseDatos = config.get("DB_NAME", "noghost");
        this.usuario = config.get("DB_USER", "noghost");
        this.contrasena = config.get("DB_PASSWORD", "");
    }

    /**
     * Todos los servicios, activos e inactivos, ordenados por nombre.
     *
     * @throws PersistenciaException si no se puede conectar o la consulta falla
     */
    public List<Servicio> listarServicios() {
        List<Servicio> servicios = new ArrayList<>();
        try (Connection conexion = abrirConexion();
             PreparedStatement sentencia = conexion.prepareStatement(SQL_LISTAR_SERVICIOS);
             ResultSet filas = sentencia.executeQuery()) {
            while (filas.next()) {
                servicios.add(leerServicio(filas));
            }
        } catch (SQLException e) {
            throw new PersistenciaException("No se pudieron listar los servicios de " + destino(), e);
        }
        return servicios;
    }

    /**
     * Guarda un servicio nuevo.
     *
     * @throws IllegalArgumentException si el servicio ya tiene identificador (para eso está
     *         {@link #actualizarServicio})
     * @throws PersistenciaException si no se puede conectar o la inserción falla
     */
    public void guardarServicio(Servicio s) {
        if (s.id() != 0) {
            throw new IllegalArgumentException("El servicio ya está guardado: id " + s.id());
        }
        try (Connection conexion = abrirConexion();
             PreparedStatement sentencia = conexion.prepareStatement(SQL_INSERTAR_SERVICIO)) {
            sentencia.setString(1, s.nombre());
            sentencia.setString(2, s.descripcion());
            sentencia.setInt(3, s.duracionMin());
            sentencia.setBigDecimal(4, s.precio());
            sentencia.setBoolean(5, s.activo());
            sentencia.executeUpdate();
        } catch (SQLException e) {
            throw new PersistenciaException("No se pudo guardar el servicio en " + destino(), e);
        }
    }

    /**
     * El servicio con ese identificador, si existe.
     *
     * @throws PersistenciaException si no se puede conectar o la consulta falla
     */
    public Optional<Servicio> buscarServicio(long id) {
        try (Connection conexion = abrirConexion();
             PreparedStatement sentencia = conexion.prepareStatement(SQL_BUSCAR_SERVICIO)) {
            sentencia.setLong(1, id);
            try (ResultSet filas = sentencia.executeQuery()) {
                return filas.next() ? Optional.of(leerServicio(filas)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new PersistenciaException("No se pudo leer el servicio de " + destino(), e);
        }
    }

    /**
     * Guarda los cambios de un servicio ya existente, incluida su baja lógica. No hay borrado
     * físico de servicios (RF-08).
     *
     * @throws IllegalArgumentException si el servicio no tiene identificador
     * @throws PersistenciaException si no existe, no se puede conectar o la actualización falla
     */
    public void actualizarServicio(Servicio s) {
        if (s.id() == 0) {
            throw new IllegalArgumentException("El servicio todavía no está guardado");
        }
        try (Connection conexion = abrirConexion();
             PreparedStatement sentencia = conexion.prepareStatement(SQL_ACTUALIZAR_SERVICIO)) {
            sentencia.setString(1, s.nombre());
            sentencia.setString(2, s.descripcion());
            sentencia.setInt(3, s.duracionMin());
            sentencia.setBigDecimal(4, s.precio());
            sentencia.setBoolean(5, s.activo());
            sentencia.setLong(6, s.id());
            if (sentencia.executeUpdate() == 0) {
                throw new PersistenciaException("No existe el servicio con id " + s.id());
            }
        } catch (SQLException e) {
            throw new PersistenciaException("No se pudo actualizar el servicio en " + destino(), e);
        }
    }

    private static Servicio leerServicio(ResultSet fila) throws SQLException {
        return new Servicio(
                fila.getLong("id"),
                fila.getString("nombre"),
                fila.getString("descripcion"),
                fila.getInt("duracion_min"),
                fila.getBigDecimal("precio"),
                fila.getBoolean("activo"));
    }

    /** Dónde intenta conectar, para mensajes de error (sin contraseña). */
    public String destino() {
        return host + ":" + puerto + "/" + baseDatos;
    }

    private Connection abrirConexion() throws SQLException {
        String url = "jdbc:mariadb://" + destino() + "?connectTimeout=" + TIMEOUT_CONEXION_MS;
        return DriverManager.getConnection(url, usuario, contrasena);
    }
}
