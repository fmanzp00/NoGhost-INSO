package es.unileon.noghost.persistencia;

import es.unileon.noghost.comunes.DAOBase;
import es.unileon.noghost.comunes.GestorConexiones;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

/**
 * Acceso a la tabla {@code vinculacion_telegram} (RF-18, CU-18): asocia cada cliente con un único
 * chat de Telegram y permite consultar o deshacer esa vinculación.
 */
public class TelegramVinculacionDAO extends DAOBase {

    private static final String SQL_BORRAR_POR_CHAT =
            "DELETE FROM vinculacion_telegram WHERE chat_id = ?";
    private static final String SQL_BORRAR_POR_CLIENTE =
            "DELETE FROM vinculacion_telegram WHERE id_cliente = ?";
    private static final String SQL_INSERTAR =
            "INSERT INTO vinculacion_telegram (id_cliente, chat_id, vinculado_en) VALUES (?, ?, ?)";
    private static final String SQL_CLIENTE_POR_CHAT =
            "SELECT id_cliente FROM vinculacion_telegram WHERE chat_id = ?";
    private static final String SQL_CHAT_POR_CLIENTE =
            "SELECT chat_id FROM vinculacion_telegram WHERE id_cliente = ?";

    private final GestorConexiones gestor;

    public TelegramVinculacionDAO() {
        this.gestor = GestorConexiones.getInstancia();
    }

    /**
     * Vincula de forma exclusiva un cliente y un chat en una transacción: si alguno de los dos
     * tenía una vinculación previa, se sustituye.
     */
    public void vincular(long idCliente, String chatId, LocalDateTime cuando) {
        if (chatId == null || chatId.isBlank()) {
            throw new IllegalArgumentException("El identificador de chat es obligatorio.");
        }
        Objects.requireNonNull(cuando, "cuando");
        String chatLimpio = chatId.strip();
        gestor.enTransaccion(() -> ejecutar("vincular un chat de Telegram", conexion -> {
            try (PreparedStatement borrarChat = conexion.prepareStatement(SQL_BORRAR_POR_CHAT)) {
                borrarChat.setString(1, chatLimpio);
                borrarChat.executeUpdate();
            }
            try (PreparedStatement borrarCliente = conexion.prepareStatement(SQL_BORRAR_POR_CLIENTE)) {
                borrarCliente.setLong(1, idCliente);
                borrarCliente.executeUpdate();
            }
            try (PreparedStatement insertar = conexion.prepareStatement(SQL_INSERTAR)) {
                insertar.setLong(1, idCliente);
                insertar.setString(2, chatLimpio);
                insertar.setTimestamp(3, Timestamp.valueOf(cuando));
                return insertar.executeUpdate();
            }
        }));
    }

    /** Desvincula el chat indicado; devuelve {@code true} si existía vinculación previa. */
    public boolean desvincularPorChat(String chatId) {
        if (chatId == null || chatId.isBlank()) {
            return false;
        }
        return ejecutar("desvincular un chat de Telegram", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_BORRAR_POR_CHAT)) {
                sentencia.setString(1, chatId.strip());
                return sentencia.executeUpdate() > 0;
            }
        });
    }

    /** Identificador del cliente vinculado a este chat, si existe. */
    public Optional<Long> buscarIdClientePorChat(String chatId) {
        if (chatId == null || chatId.isBlank()) {
            return Optional.empty();
        }
        return ejecutar("buscar el cliente vinculado a un chat", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_CLIENTE_POR_CHAT)) {
                sentencia.setString(1, chatId.strip());
                try (ResultSet filas = sentencia.executeQuery()) {
                    return filas.next() ? Optional.of(filas.getLong("id_cliente")) : Optional.empty();
                }
            }
        });
    }

    /** Identificador del chat vinculado a este cliente, si existe (usado por RF-22 avisos). */
    public Optional<String> buscarChatPorCliente(long idCliente) {
        return ejecutar("buscar el chat de Telegram de un cliente", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_CHAT_POR_CLIENTE)) {
                sentencia.setLong(1, idCliente);
                try (ResultSet filas = sentencia.executeQuery()) {
                    return filas.next() ? Optional.of(filas.getString("chat_id")) : Optional.empty();
                }
            }
        });
    }
}
