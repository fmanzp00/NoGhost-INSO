package es.unileon.noghost.bot;

import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.control.ControladorTelegram;
import es.unileon.noghost.usuarios.Cliente;
import java.util.Objects;

/**
 * Orden {@code /login <correo|teléfono> <contraseña>} del bot (RF-18, CU-18).
 */
public class ComandoLogin implements Comando {

    private final ControladorTelegram controlador;

    public ComandoLogin(ControladorTelegram controlador) {
        this.controlador = Objects.requireNonNull(controlador, "controlador");
    }

    @Override
    public String ejecutar(MensajeEntrada mensaje) {
        String[] partes = mensaje.argumentos().split("\\s+", 2);
        if (partes.length < 2 || partes[0].isBlank() || partes[1].isBlank()) {
            throw new ReglaNegocioException(
                    "Uso: /login <correo o teléfono> <contraseña>\n"
                    + "Ejemplo: /login cliente@noghost.local TuClave");
        }
        Cliente cliente = controlador.vincular(mensaje.chatId(), partes[0], partes[1]);
        return "Cuenta vinculada correctamente. ¡Hola, " + cliente.getNombre() + "!\n"
                + "Ya puedes usar /reservar, /citas, /cancelar o /desvincular.";
    }
}
