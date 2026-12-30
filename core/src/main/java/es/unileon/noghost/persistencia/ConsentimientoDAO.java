package es.unileon.noghost.persistencia;

import es.unileon.noghost.comunes.DAOBase;
import es.unileon.noghost.usuarios.ConsentimientoRGPD;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;

/** Acceso a la tabla {@code consentimiento_rgpd} (RF-41). */
public class ConsentimientoDAO extends DAOBase {

    private static final String SQL_EXISTE =
            "SELECT 1 FROM consentimiento_rgpd WHERE usuario_id = ? LIMIT 1";
    private static final String SQL_INSERTAR =
            "INSERT INTO consentimiento_rgpd (usuario_id, fecha_hora, canal, condiciones_cargo) "
            + "VALUES (?, ?, ?, ?)";

    /** {@code true} si el usuario ya aceptó alguna vez las condiciones de privacidad. */
    public boolean haAceptado(long idUsuario) {
        return ejecutar("comprobar el consentimiento de privacidad", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_EXISTE)) {
                sentencia.setLong(1, idUsuario);
                try (ResultSet filas = sentencia.executeQuery()) {
                    return filas.next();
                }
            }
        });
    }

    /** Guarda el consentimiento del usuario. */
    public void guardar(long idUsuario, ConsentimientoRGPD consentimiento) {
        ejecutar("guardar el consentimiento de privacidad", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_INSERTAR)) {
                sentencia.setLong(1, idUsuario);
                sentencia.setTimestamp(2, Timestamp.valueOf(consentimiento.fechaHora()));
                sentencia.setString(3, consentimiento.canal().name());
                sentencia.setBoolean(4, consentimiento.condicionesCargo());
                return sentencia.executeUpdate();
            }
        });
    }
}
