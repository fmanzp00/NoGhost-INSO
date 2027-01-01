package es.unileon.noghost.persistencia;

import es.unileon.noghost.comunes.DAOBase;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.negocio.Servicio;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * DAO de la agenda: por ahora, el catálogo de servicios (tabla {@code servicio}).
 *
 * <p>Hereda de {@link DAOBase}: la conexión, su cierre y la conversión de errores a
 * {@link PersistenciaException} los hace la clase base. Crear el objeto no conecta con la base
 * de datos.
 */
public class AgendaDAO extends DAOBase {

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

    /**
     * Todos los servicios, activos e inactivos, ordenados por nombre.
     *
     * @throws PersistenciaException si no se puede conectar o la consulta falla
     */
    public List<Servicio> listarServicios() {
        return ejecutar("listar los servicios del catálogo", conexion -> {
            List<Servicio> servicios = new ArrayList<>();
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_LISTAR_SERVICIOS);
                 ResultSet filas = sentencia.executeQuery()) {
                while (filas.next()) {
                    servicios.add(leerServicio(filas));
                }
            }
            return servicios;
        });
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
        ejecutar("guardar el servicio", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_INSERTAR_SERVICIO)) {
                rellenar(sentencia, s);
                return sentencia.executeUpdate();
            }
        });
    }

    /**
     * El servicio con ese identificador, si existe.
     *
     * @throws PersistenciaException si no se puede conectar o la consulta falla
     */
    public Optional<Servicio> buscarServicio(long id) {
        return ejecutar("leer el servicio", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_BUSCAR_SERVICIO)) {
                sentencia.setLong(1, id);
                try (ResultSet filas = sentencia.executeQuery()) {
                    return filas.next() ? Optional.of(leerServicio(filas)) : Optional.empty();
                }
            }
        });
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
        ejecutar("actualizar el servicio", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_ACTUALIZAR_SERVICIO)) {
                rellenar(sentencia, s);
                sentencia.setLong(6, s.id());
                if (sentencia.executeUpdate() == 0) {
                    throw new PersistenciaException("No existe el servicio con id " + s.id());
                }
                return null;
            }
        });
    }

    /** Los cinco primeros parámetros, comunes al alta y a la actualización. */
    private static void rellenar(PreparedStatement sentencia, Servicio s) throws SQLException {
        sentencia.setString(1, s.nombre());
        sentencia.setString(2, s.descripcion());
        sentencia.setInt(3, s.duracionMin());
        sentencia.setBigDecimal(4, s.precio());
        sentencia.setBoolean(5, s.activo());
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
}
