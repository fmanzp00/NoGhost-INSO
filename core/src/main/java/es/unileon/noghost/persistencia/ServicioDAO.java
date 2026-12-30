package es.unileon.noghost.persistencia;

import es.unileon.noghost.comunes.DAOBase;
import es.unileon.noghost.negocio.Servicio;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/**
 * Acceso a la tabla {@code servicio}.
 *
 * <p>Hereda de {@link DAOBase}: la conexión, su cierre y la conversión de errores a
 * {@link es.unileon.noghost.comunes.PersistenciaException} los hace la clase base.
 */
public class ServicioDAO extends DAOBase {

    private static final String SQL_LISTAR_ACTIVOS =
            "SELECT id, nombre, duracion_min, precio, activo "
            + "FROM servicio WHERE activo = TRUE ORDER BY nombre";

    /**
     * Servicios activos ordenados por nombre.
     *
     * @throws es.unileon.noghost.comunes.PersistenciaException si no se puede conectar o la
     *         consulta falla
     */
    public List<Servicio> listarActivos() {
        return ejecutar("listar los servicios activos", conexion -> {
            List<Servicio> servicios = new ArrayList<>();
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_LISTAR_ACTIVOS);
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
        });
    }
}
