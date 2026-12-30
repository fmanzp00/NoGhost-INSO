package es.unileon.noghost.bot;

import java.util.Objects;

/**
 * Mensaje recibido desde la API de Telegram tras consultar {@code getUpdates}.
 *
 * @param updateId identificador incremental de la actualización en Telegram
 * @param chatId   identificador del chat remitente
 * @param texto    texto escrito por el usuario
 */
public record ActualizacionTelegram(long updateId, String chatId, String texto) {

    public ActualizacionTelegram {
        if (chatId == null || chatId.isBlank()) {
            throw new IllegalArgumentException("El identificador de chat es obligatorio.");
        }
        Objects.requireNonNull(texto, "texto");
    }
}
