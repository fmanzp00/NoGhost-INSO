package es.unileon.noghost.persistencia;

import es.unileon.noghost.antighosting.EstadoPenalizacion;
import es.unileon.noghost.antighosting.Penalizacion;
import es.unileon.noghost.antighosting.TipoPenalizacion;
import es.unileon.noghost.comunes.DAOBase;
import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.Porcentaje;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Acceso a la tabla {@code penalizacion} para registrar y consultar penalizaciones Anti-Ghosting
 * (RF-04, RF-02 y RF-32).
 */
public class PenalizacionDAO extends DAOBase {

    private static final String COLUMNAS =
            "id, id_cita, id_cliente, tipo, porcentaje, importe, estado, motivo, fecha_creacion";

    private static final String SQL_INSERTAR =
            "INSERT INTO penalizacion (id_cita, id_cliente, tipo, porcentaje, importe, estado, "
            + "motivo, fecha_creacion) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String SQL_ACTUALIZAR_ESTADO =
            "UPDATE penalizacion SET estado = ? WHERE id = ?";

    private static final String SQL_POR_CITA =
            "SELECT " + COLUMNAS + " FROM penalizacion WHERE id_cita = ?";

    private static final String SQL_PENDIENTES_CLIENTE =
            "SELECT " + COLUMNAS + " FROM penalizacion WHERE id_cliente = ? AND estado = 'PENDIENTE' "
            + "ORDER BY fecha_creacion ASC, id ASC";

    /** Guarda una penalización nueva y le asigna el id generado en base de datos. */
    public void guardar(Penalizacion penalizacion) {
        if (penalizacion == null) {
            throw new IllegalArgumentException("La penalización no puede ser nula.");
        }
        long idGenerado = ejecutar("registrar una penalización", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(
                    SQL_INSERTAR, Statement.RETURN_GENERATED_KEYS)) {
                sentencia.setLong(1, penalizacion.getIdCita());
                sentencia.setLong(2, penalizacion.getIdCliente());
                sentencia.setString(3, penalizacion.getTipo().name());
                sentencia.setBigDecimal(4, penalizacion.getPorcentaje().valor());
                sentencia.setBigDecimal(5, penalizacion.getImporte());
                sentencia.setString(6, penalizacion.getEstado().name());
                if (penalizacion.getMotivo() == null) {
                    sentencia.setNull(7, Types.VARCHAR);
                } else {
                    sentencia.setString(7, penalizacion.getMotivo());
                }
                sentencia.setTimestamp(8, Timestamp.valueOf(penalizacion.getFechaCreacion()));
                sentencia.executeUpdate();
                try (ResultSet claves = sentencia.getGeneratedKeys()) {
                    return claves.next() ? claves.getLong(1) : 0L;
                }
            }
        });
        if (idGenerado > 0 && penalizacion.getId() == 0) {
            penalizacion.asignarId(idGenerado);
        }
    }

    /** Actualiza el estado de cobro o anulación de una penalización ya registrada. */
    public void actualizarEstado(Penalizacion penalizacion) {
        if (penalizacion == null || penalizacion.getId() <= 0) {
            throw new IllegalArgumentException("La penalización debe existir en la base de datos.");
        }
        ejecutar("actualizar el estado de una penalización", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_ACTUALIZAR_ESTADO)) {
                sentencia.setString(1, penalizacion.getEstado().name());
                sentencia.setLong(2, penalizacion.getId());
                return sentencia.executeUpdate();
            }
        });
    }

    /** Penalización asociada a una cita concreta, si existe. */
    public Optional<Penalizacion> buscarPorCita(long idCita) {
        return ejecutar("buscar la penalización de una cita", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_POR_CITA)) {
                sentencia.setLong(1, idCita);
                try (ResultSet filas = sentencia.executeQuery()) {
                    return filas.next() ? Optional.of(leer(filas)) : Optional.empty();
                }
            }
        });
    }

    /** Penalizaciones pendientes de pago de un cliente, ordenadas cronológicamente. */
    public List<Penalizacion> listarPendientesDeCliente(long idCliente) {
        return ejecutar("listar las penalizaciones pendientes de un cliente", conexion -> {
            List<Penalizacion> resultado = new ArrayList<>();
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_PENDIENTES_CLIENTE)) {
                sentencia.setLong(1, idCliente);
                try (ResultSet filas = sentencia.executeQuery()) {
                    while (filas.next()) {
                        resultado.add(leer(filas));
                    }
                }
            }
            return List.copyOf(resultado);
        });
    }

    private static Penalizacion leer(ResultSet fila) throws SQLException {
        return new Penalizacion(
                fila.getLong("id"),
                fila.getLong("id_cita"),
                fila.getLong("id_cliente"),
                TipoPenalizacion.valueOf(fila.getString("tipo")),
                new Porcentaje(fila.getBigDecimal("porcentaje")),
                Dinero.euros(fila.getBigDecimal("importe")),
                EstadoPenalizacion.valueOf(fila.getString("estado")),
                fila.getTimestamp("fecha_creacion").toLocalDateTime(),
                fila.getString("motivo"));
    }
}
