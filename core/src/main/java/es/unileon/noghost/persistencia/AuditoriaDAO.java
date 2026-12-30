package es.unileon.noghost.persistencia;

import es.unileon.noghost.comunes.DAOBase;
import es.unileon.noghost.usuarios.RegistroAuditoria;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.Optional;

/**
 * Acceso a la tabla {@code registro_auditoria} (RF-17). Solo inserta y lee: la tabla es de solo
 * añadido y la base de datos rechaza cualquier UPDATE o DELETE (db/init/12-auditoria.sql).
 */
public class AuditoriaDAO extends DAOBase {

    private static final String SQL_INSERTAR =
            "INSERT INTO registro_auditoria (fecha_hora, usuario_id, tipo_accion, "
            + "entidad_afectada, valor_anterior, valor_nuevo, justificacion, resultado) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
    private static final String SQL_POR_ID =
            "SELECT id, fecha_hora, usuario_id, tipo_accion, entidad_afectada, valor_anterior, "
            + "valor_nuevo, justificacion, resultado FROM registro_auditoria WHERE id = ?";

    /**
     * Guarda la entrada y devuelve su id.
     *
     * @throws es.unileon.noghost.comunes.PersistenciaException si la BD no responde
     */
    public long insertar(RegistroAuditoria registro) {
        return ejecutar("guardar un registro de auditoría", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_INSERTAR,
                    Statement.RETURN_GENERATED_KEYS)) {
                sentencia.setTimestamp(1, Timestamp.valueOf(registro.fechaHora()));
                if (registro.idEjecutor() == null) {
                    sentencia.setNull(2, Types.INTEGER);
                } else {
                    sentencia.setLong(2, registro.idEjecutor());
                }
                sentencia.setString(3, registro.tipoAccion());
                sentencia.setString(4, registro.entidadAfectada());
                sentencia.setString(5, registro.valorAnterior());
                sentencia.setString(6, registro.valorNuevo());
                sentencia.setString(7, registro.justificacion());
                sentencia.setString(8, registro.resultado());
                sentencia.executeUpdate();
                try (ResultSet claves = sentencia.getGeneratedKeys()) {
                    claves.next();
                    return claves.getLong(1);
                }
            }
        });
    }

    /** La entrada con ese id, si existe. */
    public Optional<RegistroAuditoria> buscarPorId(long id) {
        return ejecutar("leer un registro de auditoría", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_POR_ID)) {
                sentencia.setLong(1, id);
                try (ResultSet fila = sentencia.executeQuery()) {
                    if (!fila.next()) {
                        return Optional.empty();
                    }
                    long ejecutor = fila.getLong("usuario_id");
                    boolean sinEjecutor = fila.wasNull();
                    return Optional.of(new RegistroAuditoria(
                            fila.getLong("id"),
                            fila.getTimestamp("fecha_hora").toLocalDateTime(),
                            sinEjecutor ? null : ejecutor,
                            fila.getString("tipo_accion"),
                            fila.getString("entidad_afectada"),
                            fila.getString("valor_anterior"),
                            fila.getString("valor_nuevo"),
                            fila.getString("justificacion"),
                            fila.getString("resultado")));
                }
            }
        });
    }
}
