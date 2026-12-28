package es.unileon.noghost.bot;

import java.util.Locale;
import java.util.Objects;

/**
 * Mensaje recibido por el bot ya normalizado en identificador de chat, orden y argumentos.
 *
 * @param chatId      identificador del chat remitente
 * @param textoRaw    texto original recibido
 * @param orden       orden normalizada en minúsculas sin sufijo {@code @bot}, o cadena vacía si no empieza por {@code /}
 * @param argumentos  resto del texto tras la orden, limpio de espacios extremos
 */
public record MensajeEntrada(String chatId, String textoRaw, String orden, String argumentos) {

    public MensajeEntrada {
        if (chatId == null || chatId.isBlank()) {
            throw new IllegalArgumentException("El identificador del chat es obligatorio.");
        }
        Objects.requireNonNull(textoRaw, "textoRaw");
        Objects.requireNonNull(orden, "orden");
        Objects.requireNonNull(argumentos, "argumentos");
    }

    /** Analiza un texto recibido en un chat y extrae la orden (p. ej. {@code /login}) y sus argumentos. */
    public static MensajeEntrada parsear(String chatId, String texto) {
        String limpio = texto == null ? "" : texto.strip();
        if (!limpio.startsWith("/")) {
            return new MensajeEntrada(chatId, limpio, "", limpio);
        }
        int primerEspacio = indicePrimerEspacio(limpio);
        String primeraPalabra = primerEspacio < 0 ? limpio : limpio.substring(0, primerEspacio);
        String argumentos = primerEspacio < 0 ? "" : limpio.substring(primerEspacio + 1).strip();

        int arroba = primeraPalabra.indexOf('@');
        String ordenSinMencion = arroba > 0 ? primeraPalabra.substring(0, arroba) : primeraPalabra;
        return new MensajeEntrada(chatId, limpio, ordenSinMencion.toLowerCase(Locale.ROOT), argumentos);
    }

    private static int indicePrimerEspacio(String texto) {
        for (int i = 0; i < texto.length(); i++) {
            if (Character.isWhitespace(texto.charAt(i))) {
                return i;
            }
        }
        return -1;
    }
}
