package es.unileon.noghost.mensajeria;

import es.unileon.noghost.usuarios.Cliente;
import java.time.LocalDateTime;
import java.util.Objects;

/** Aviso con un texto escrito tal cual, sin plantilla (por ejemplo, un mensaje del local). */
public class MensajePersonalizado extends Notificacion {

    public static final String TIPO = "PERSONALIZADO";

    private final String texto;

    public MensajePersonalizado(Cliente destinatario, LocalDateTime fechaHora, String texto) {
        super(destinatario, fechaHora);
        Objects.requireNonNull(texto, "texto");
        if (texto.isBlank()) {
            throw new IllegalArgumentException("El aviso no puede estar vacío");
        }
        this.texto = texto.strip();
    }

    @Override
    public String componerTexto() {
        return texto;
    }

    @Override
    public String getTipo() {
        return TIPO;
    }
}
