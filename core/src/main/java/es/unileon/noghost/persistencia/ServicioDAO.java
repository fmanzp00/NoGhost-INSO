package es.unileon.noghost.persistencia;

import es.unileon.noghost.config.Configuracion;
import es.unileon.noghost.negocio.Servicio;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Acceso a la tabla {@code servicio}.
 *
 * <p>TODO(PT0.J): esta conexión directa con DriverManager es provisional, solo para la
 * prueba de extremo a extremo de la Fase 0. Se sustituye por GestorConexiones y DAOBase.
 */
public class ServicioDAO {

    private static final String SQL_LISTAR_ACTIVOS =
            "SELECT id, nombre, duracion_min, precio, activo "
            + "FROM servicio WHERE activo = TRUE ORDER BY nombre";

    /** Milisegundos máximos para conectar: si la BD no está levantada, fallar rápido. */
    private static final int TIMEOUT_CONEXION_MS = 3000;

    private final String host;
    private final String puerto;
    private final String baseDatos;
    private final String usuario;
    private final String contrasena;

    public ServicioDAO() {
        this(Configuracion.cargar());
    }

    public ServicioDAO(Configuracion config) {
        this.host = config.get("DB_HOST", "localhost");
        this.puerto = config.get("DB_PORT", "3306");
        this.baseDatos = config.get("DB_NAME", "noghost");
        this.usuario = config.get("DB_USER", "noghost");
        this.contrasena = config.get("DB_PASSWORD", "");
    }

    /**
     * Servicios activos ordenados por nombre.
     *
     * @throws SQLException si no se puede conectar o la consulta falla
     */
    public List<Servicio> listarActivos() throws SQLException {
        List<Servicio> servicios = new ArrayList<>();
        try (Connection conexion = abrirConexion();
             PreparedStatement sentencia = conexion.prepareStatement(SQL_LISTAR_ACTIVOS);
             ResultSet filas = sentencia.executeQuery()) {
            while (filas.next()) {
                servicios.add(new Servicio(
                        filas.getLong("id"),
                        filas.getString("nombre"),
                        filas.getInt("duracion_min"),
                        filas.getBigDecimal("precio"),
                        filas.getBoolean("activo")));
            }
        }
        return servicios;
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
