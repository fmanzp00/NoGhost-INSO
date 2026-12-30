package es.unileon.noghost.mensajeria;

import java.time.LocalDateTime;

/**
 * Un aviso tal como se lee del panel: ya compuesto, así que no hace falta saber de qué
 * subclase de {@link Notificacion} salió.
 */
public record AvisoDelPanel(long id, String tipo, String texto, LocalDateTime fechaHora,
        boolean mostradaEnPanel, boolean enviadaPorTelegram) {
}
