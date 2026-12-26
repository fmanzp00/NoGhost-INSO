package es.unileon.noghost.comunes;

/** Por dónde llega algo al sistema: el alta de un cliente, una reserva, una cancelación... */
public enum Canal {
    TELEGRAM,
    ESCRITORIO,
    PRESENCIAL,
    TELEFONICA
}
