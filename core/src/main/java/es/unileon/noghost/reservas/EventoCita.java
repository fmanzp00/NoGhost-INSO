package es.unileon.noghost.reservas;

import es.unileon.noghost.usuarios.Cliente;
import java.util.Objects;

/**
 * El aviso que {@link PublicadorEventos} entrega a cada {@link ObservadorCita} cuando cambia una
 * cita (patrón Observer).
 *
 * @param tipo         qué ha pasado
 * @param idCita       la cita afectada (quien necesite la cita entera la lee por su id)
 * @param destinatario el cliente de la cita
 * @param porLocal     {@code true} si lo hizo el personal del local, {@code false} si el cliente
 * @param motivo       motivo o justificación, si lo hay ({@code null} si no)
 */
public record EventoCita(TipoEvento tipo, long idCita, Cliente destinatario, boolean porLocal,
        String motivo) {

    public EventoCita {
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(destinatario, "destinatario");
    }
}
