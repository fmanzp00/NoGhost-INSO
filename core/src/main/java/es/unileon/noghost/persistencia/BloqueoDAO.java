package es.unileon.noghost.persistencia;

import es.unileon.noghost.antighosting.Bloqueo;
import es.unileon.noghost.comunes.DAOBase;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Acceso a la tabla {@code bloqueo_cliente} para gestionar la lista negra de clientes (RF-20).
 */
public class BloqueoDAO extends DAOBase {

    private static final String SELECT_BASE = """
            SELECT id, id_cliente, motivo, fecha_inicio, fecha_fin, activo, fecha_levantamiento
            FROM bloqueo_cliente
            """;

    private static final String SQL_INSERTAR = """
            INSERT INTO bloqueo_cliente (
                id_cliente, motivo, fecha_inicio, fecha_fin, activo, fecha_levantamiento
            ) VALUES (?, ?, ?, ?, ?, ?)
            """;

    private static final String SQL_ACTIVO_CLIENTE = SELECT_BASE
            + " WHERE id_cliente = ? AND activo = TRUE AND (fecha_fin IS NULL OR fecha_fin > ?) "
            + " ORDER BY fecha_inicio DESC LIMIT 1";

    private static final String SQL_VENCIDOS = SELECT_BASE
            + " WHERE activo = TRUE AND fecha_fin IS NOT NULL AND fecha_fin <= ? "
            + " ORDER BY fecha_fin ASC, id ASC";

    private static final String SQL_LEVANTAR = """
            UPDATE bloqueo_cliente
            SET activo = FALSE, fecha_levantamiento = ?
            WHERE id = ? AND activo = TRUE
            """;

    public void guardar(Bloqueo bloqueo) {
        if (bloqueo == null) {
            throw new IllegalArgumentException("El bloqueo a guardar no puede ser nulo.");
        }
        ejecutar("guardar un bloqueo en la lista negra", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(
                    SQL_INSERTAR, Statement.RETURN_GENERATED_KEYS)) {
                sentencia.setLong(1, bloqueo.getIdCliente());
                sentencia.setString(2, bloqueo.getMotivo());
                sentencia.setTimestamp(3, Timestamp.valueOf(bloqueo.getFechaInicio()));
                if (bloqueo.getFechaFin() == null) {
                    sentencia.setNull(4, Types.TIMESTAMP);
                } else {
                    sentencia.setTimestamp(4, Timestamp.valueOf(bloqueo.getFechaFin()));
                }
                sentencia.setBoolean(5, bloqueo.isActivo());
                if (bloqueo.getFechaLevantamiento() == null) {
                    sentencia.setNull(6, Types.TIMESTAMP);
                } else {
                    sentencia.setTimestamp(6, Timestamp.valueOf(bloqueo.getFechaLevantamiento()));
                }
                sentencia.executeUpdate();
                try (ResultSet claves = sentencia.getGeneratedKeys()) {
                    if (claves.next()) {
                        bloqueo.asignarId(claves.getLong(1));
                    }
                }
                return null;
            }
        });
    }

    public Optional<Bloqueo> buscarActivoDeCliente(long idCliente, LocalDateTime ahora) {
        if (ahora == null) {
            throw new IllegalArgumentException("La fecha de referencia es obligatoria.");
        }
        return ejecutar("consultar bloqueo activo de cliente", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_ACTIVO_CLIENTE)) {
                sentencia.setLong(1, idCliente);
                sentencia.setTimestamp(2, Timestamp.valueOf(ahora));
                try (ResultSet filas = sentencia.executeQuery()) {
                    return filas.next() ? Optional.of(leerBloqueo(filas)) : Optional.empty();
                }
            }
        });
    }

    public boolean estaEnListaNegra(long idCliente, LocalDateTime ahora) {
        return buscarActivoDeCliente(idCliente, ahora).isPresent();
    }

    /** Devuelve los bloqueos temporales activos cuya fecha de fin ya se ha cumplido. */
    public List<Bloqueo> buscarVencidos(LocalDateTime ahora) {
        if (ahora == null) {
            throw new IllegalArgumentException("La fecha de referencia es obligatoria.");
        }
        return ejecutar("buscar bloqueos vencidos en lista negra", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_VENCIDOS)) {
                sentencia.setTimestamp(1, Timestamp.valueOf(ahora));
                List<Bloqueo> resultado = new ArrayList<>();
                try (ResultSet filas = sentencia.executeQuery()) {
                    while (filas.next()) {
                        resultado.add(leerBloqueo(filas));
                    }
                }
                return List.copyOf(resultado);
            }
        });
    }

    public boolean levantar(long idBloqueo, LocalDateTime ahora) {
        if (ahora == null) {
            throw new IllegalArgumentException("La fecha de levantamiento es obligatoria.");
        }
        return ejecutar("levantar un bloqueo de la lista negra", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_LEVANTAR)) {
                sentencia.setTimestamp(1, Timestamp.valueOf(ahora));
                sentencia.setLong(2, idBloqueo);
                return sentencia.executeUpdate() == 1;
            }
        });
    }

    private static Bloqueo leerBloqueo(ResultSet fila) throws SQLException {
        Timestamp fin = fila.getTimestamp("fecha_fin");
        Timestamp levantamiento = fila.getTimestamp("fecha_levantamiento");
        return new Bloqueo(
                fila.getLong("id"),
                fila.getLong("id_cliente"),
                fila.getString("motivo"),
                fila.getTimestamp("fecha_inicio").toLocalDateTime(),
                fin == null ? null : fin.toLocalDateTime(),
                fila.getBoolean("activo"),
                levantamiento == null ? null : levantamiento.toLocalDateTime());
    }
}
