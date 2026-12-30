package es.unileon.noghost.control;

/**
 * Resultado de dar de alta un usuario (RF-11): su ficha y la contraseña provisional que el
 * administrador le entrega en mano. La contraseña solo se ve aquí: en la BD queda su hash.
 */
public record AltaUsuario(FichaUsuario ficha, String claveProvisional) {
}
