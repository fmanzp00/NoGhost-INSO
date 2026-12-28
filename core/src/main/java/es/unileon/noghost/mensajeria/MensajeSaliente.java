package es.unileon.noghost.mensajeria;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Un mensaje que espera en la cola de salida a que el bot lo envíe (patrón outbox, RF-22). La
 * app nunca llama a Telegram: deja aquí el mensaje y el bot, que tiene el token, lo manda.
 *
 * @param id       {@code null} hasta que se guarda
 * @param tipo     {@link #TELEGRAM} o {@link #CORREO}
 * @param destino  el chat de Telegram o la dirección de correo
 * @param asunto   solo para correo ({@code null} en Telegram)
 * @param cuerpo   el texto del mensaje
 * @param creadoEn cuándo se dejó en la cola
 * @param enviado  si el bot ya lo ha enviado
 */
public record MensajeSaliente(Long id, String tipo, String destino, String asunto, String cuerpo,
        LocalDateTime creadoEn, boolean enviado) {

    public static final String TELEGRAM = "TELEGRAM";
    public static final String CORREO = "CORREO";

    public MensajeSaliente {
        Objects.requireNonNull(tipo, "tipo");
        if (!TELEGRAM.equals(tipo) && !CORREO.equals(tipo)) {
            throw new IllegalArgumentException("Tipo de mensaje desconocido: " + tipo);
        }
        Objects.requireNonNull(destino, "destino");
        Objects.requireNonNull(cuerpo, "cuerpo");
        Objects.requireNonNull(creadoEn, "creadoEn");
        if (destino.isBlank() || cuerpo.isBlank()) {
            throw new IllegalArgumentException("El mensaje necesita destino y texto");
        }
    }

    /** Un mensaje de Telegram nuevo, aún sin guardar ni enviar. */
    public static MensajeSaliente telegram(String chatId, String texto, LocalDateTime ahora) {
        return new MensajeSaliente(null, TELEGRAM, chatId, null, texto, ahora, false);
    }
}
