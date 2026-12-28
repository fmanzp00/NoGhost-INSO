package es.unileon.noghost.persistencia;

import es.unileon.noghost.comunes.DAOBase;
import es.unileon.noghost.mensajeria.AvisoDelPanel;
import es.unileon.noghost.mensajeria.Notificacion;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Acceso a la tabla {@code notificacion}, que es el panel de avisos del cliente (RF-22). */
public class NotificacionDAO extends DAOBase {

    private static final String SQL_INSERTAR =
            "INSERT INTO notificacion (cliente_id, tipo, texto, fecha_hora, mostrada_en_panel, "
            + "enviada_por_telegram) VALUES (?, ?, ?, ?, ?, ?)";
    private static final String SQL_DEL_PANEL =
            "SELECT id, tipo, texto, fecha_hora, mostrada_en_panel, enviada_por_telegram "
            + "FROM notificacion WHERE cliente_id = ? ORDER BY fecha_hora DESC, id DESC";

    /**
     * Guarda el aviso en el panel del cliente y le asigna su id.
     *
     * @throws es.unileon.noghost.comunes.PersistenciaException si la BD no responde
     */
    public void guardar(Notificacion n) {
        Objects.requireNonNull(n, "n");
        long id = ejecutar("guardar un aviso en el panel", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_INSERTAR,
                    Statement.RETURN_GENERATED_KEYS)) {
                sentencia.setLong(1, n.getDestinatario().getId());
                sentencia.setString(2, n.getTipo());
                sentencia.setString(3, n.componerTexto());
                sentencia.setTimestamp(4, Timestamp.valueOf(n.getFechaHora()));
                sentencia.setBoolean(5, n.isMostradaEnPanel());
                sentencia.setBoolean(6, n.isEnviadaPorTelegram());
                sentencia.executeUpdate();
                try (ResultSet claves = sentencia.getGeneratedKeys()) {
                    claves.next();
                    return claves.getLong(1);
                }
            }
        });
        n.asignarId(id);
    }

    /** Los avisos del cliente, del más reciente al más antiguo. */
    public List<AvisoDelPanel> delPanel(long idCliente) {
        return ejecutar("leer el panel de avisos", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_DEL_PANEL)) {
                sentencia.setLong(1, idCliente);
                try (ResultSet fila = sentencia.executeQuery()) {
                    List<AvisoDelPanel> avisos = new ArrayList<>();
                    while (fila.next()) {
                        avisos.add(new AvisoDelPanel(
                                fila.getLong("id"),
                                fila.getString("tipo"),
                                fila.getString("texto"),
                                fila.getTimestamp("fecha_hora").toLocalDateTime(),
                                fila.getBoolean("mostrada_en_panel"),
                                fila.getBoolean("enviada_por_telegram")));
                    }
                    return avisos;
                }
            }
        });
    }
}
