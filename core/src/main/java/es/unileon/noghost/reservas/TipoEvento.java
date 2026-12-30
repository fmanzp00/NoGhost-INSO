package es.unileon.noghost.reservas;

/** Qué le ha pasado a una cita (patrón Observer, RF-15). */
public enum TipoEvento {
    CREADA,
    MODIFICADA,
    MOVIDA,
    CANCELADA,
    NO_ASISTIDA,
    PERDONADA
}
