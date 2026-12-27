package es.unileon.noghost.usuarios;

import es.unileon.noghost.comunes.Canal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Prueba de que un cliente aceptó las condiciones de privacidad (RF-41, RGPD): cuándo, por dónde
 * y si incluían las condiciones de cargo en la tarjeta.
 */
public record ConsentimientoRGPD(LocalDateTime fechaHora, Canal canal, boolean condicionesCargo) {

    public ConsentimientoRGPD {
        Objects.requireNonNull(fechaHora, "fechaHora");
        Objects.requireNonNull(canal, "canal");
    }
}
