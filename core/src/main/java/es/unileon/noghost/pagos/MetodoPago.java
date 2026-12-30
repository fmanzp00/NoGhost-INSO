package es.unileon.noghost.pagos;

import java.time.LocalDateTime;

/** Tarjeta registrada, representada por su token (DCD Fig. 13). */
public class MetodoPago {

    private final String token;
    private final LocalDateTime fechaRegistro;
    private boolean valido = true;

    public MetodoPago(String token, LocalDateTime fechaRegistro) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Falta el token del método de pago.");
        }
        if (fechaRegistro == null) {
            throw new IllegalArgumentException("Falta la fecha de registro.");
        }
        this.token = token;
        this.fechaRegistro = fechaRegistro;
    }

    public String getToken() {
        return token;
    }

    public LocalDateTime getFechaRegistro() {
        return fechaRegistro;
    }

    public boolean isValido() {
        return valido;
    }

    public void invalidar() {
        valido = false;
    }
}
