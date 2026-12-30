package es.unileon.noghost.mensajeria;

import es.unileon.noghost.comunes.IntegracionException;
import java.util.ArrayList;
import java.util.List;

/**
 * Canal falso para los tests: en lugar de llamar a Telegram escribe el mensaje en la consola y
 * lo apunta. Se puede apagar o hacer que falle para probar esos casos.
 */
class CanalConsola implements CanalMensajeria {

    /** Lo que se habría mandado: «chat: texto». */
    final List<String> enviados = new ArrayList<>();
    boolean disponible = true;
    boolean falla;

    @Override
    public void enviar(String destinatario, String texto) {
        if (falla) {
            throw new IntegracionException("Telegram no responde (falso)");
        }
        System.out.println("[Telegram falso] al chat " + destinatario + ": " + texto);
        enviados.add(destinatario + ": " + texto);
    }

    @Override
    public boolean estaDisponible() {
        return disponible;
    }
}
