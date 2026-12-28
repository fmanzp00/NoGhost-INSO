package es.unileon.noghost.persistencia;

import es.unileon.noghost.comunes.DAOBase;
import es.unileon.noghost.mensajeria.AvisoDelPanel;
import es.unileon.noghost.mensajeria.MensajeSaliente;
import es.unileon.noghost.mensajeria.Notificacion;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Acceso a las tablas {@code notificacion}, que es el panel de avisos del cliente, y
 * {@code mensaje_saliente}, la cola de mensajes que envía el bot (RF-22).
 */
public class NotificacionDAO extends DAOBase {

    private static final String SQL_INSERTAR =
            "INSERT INTO notificacion (cliente_id, tipo, texto, fecha_hora, mostrada_en_panel, "
            + "enviada_por_telegram) VALUES (?, ?, ?, ?, ?, ?)";
    private static final String SQL_DEL_PANEL =
            "SELECT id, tipo, texto, fecha_hora, mostrada_en_panel, enviada_por_telegram "
            + "FROM notificacion WHERE cliente_id = ? ORDER BY fecha_hora DESC, id DESC";
    private static final String SQL_SIN_MOSTRAR =
            "SELECT COUNT(*) FROM notificacion WHERE cliente_id = ? AND mostrada_en_panel = FALSE";
    private static final String SQL_MARCAR_MOSTRADAS =
            "UPDATE notificacion SET mostrada_en_panel = TRUE "
            + "WHERE cliente_id = ? AND mostrada_en_panel = FALSE";
    private static final String SQL_ENCOLAR =
            "INSERT INTO mensaje_saliente (tipo, destino, asunto, cuerpo, creado_en) "
            + "VALUES (?, ?, ?, ?, ?)";
    private static final String SQL_PENDIENTES =
            "SELECT id, tipo, destino, asunto, cuerpo, creado_en, enviado FROM mensaje_saliente "
            + "WHERE enviado = FALSE ORDER BY creado_en, id LIMIT ?";
    private static final String SQL_MARCAR_ENVIADO =
            "UPDATE mensaje_saliente SET enviado = TRUE, enviado_en = ? "
            + "WHERE id = ? AND enviado = FALSE";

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

    /** Cuántos avisos del cliente aún no ha visto en su panel. */
    public int contarSinMostrar(long idCliente) {
        return ejecutar("contar los avisos sin ver", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_SIN_MOSTRAR)) {
                sentencia.setLong(1, idCliente);
                try (ResultSet fila = sentencia.executeQuery()) {
                    fila.next();
                    return fila.getInt(1);
                }
            }
        });
    }

    /** El cliente ha abierto su panel: todos sus avisos quedan como vistos. */
    public int marcarMostradas(long idCliente) {
        return ejecutar("marcar los avisos como vistos", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_MARCAR_MOSTRADAS)) {
                sentencia.setLong(1, idCliente);
                return sentencia.executeUpdate();
            }
        });
    }

    /**
     * Deja un mensaje en la cola de salida y devuelve su id.
     *
     * @throws es.unileon.noghost.comunes.PersistenciaException si la BD no responde
     */
    public long encolar(MensajeSaliente m) {
        Objects.requireNonNull(m, "m");
        return ejecutar("dejar un mensaje en la cola de salida", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_ENCOLAR,
                    Statement.RETURN_GENERATED_KEYS)) {
                sentencia.setString(1, m.tipo());
                sentencia.setString(2, m.destino());
                sentencia.setString(3, m.asunto());
                sentencia.setString(4, m.cuerpo());
                sentencia.setTimestamp(5, Timestamp.valueOf(m.creadoEn()));
                sentencia.executeUpdate();
                try (ResultSet claves = sentencia.getGeneratedKeys()) {
                    claves.next();
                    return claves.getLong(1);
                }
            }
        });
    }

    /** Los mensajes que el bot aún no ha enviado, del más antiguo al más nuevo. */
    public List<MensajeSaliente> pendientesDeEnvio(int maximo) {
        return ejecutar("leer la cola de salida", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_PENDIENTES)) {
                sentencia.setInt(1, maximo);
                try (ResultSet fila = sentencia.executeQuery()) {
                    List<MensajeSaliente> pendientes = new ArrayList<>();
                    while (fila.next()) {
                        pendientes.add(new MensajeSaliente(
                                fila.getLong("id"),
                                fila.getString("tipo"),
                                fila.getString("destino"),
                                fila.getString("asunto"),
                                fila.getString("cuerpo"),
                                fila.getTimestamp("creado_en").toLocalDateTime(),
                                fila.getBoolean("enviado")));
                    }
                    return pendientes;
                }
            }
        });
    }

    /**
     * El bot ya lo ha enviado. Devuelve {@code false} si ya estaba marcado, para no enviarlo dos
     * veces.
     */
    public boolean marcarEnviado(long idMensaje, LocalDateTime cuando) {
        return ejecutar("marcar un mensaje como enviado", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_MARCAR_ENVIADO)) {
                sentencia.setTimestamp(1, Timestamp.valueOf(cuando));
                sentencia.setLong(2, idMensaje);
                return sentencia.executeUpdate() == 1;
            }
        });
    }
}
