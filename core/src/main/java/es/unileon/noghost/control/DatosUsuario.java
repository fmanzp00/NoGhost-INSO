package es.unileon.noghost.control;

import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.usuarios.Rol;

/**
 * Lo que el administrador escribe en el formulario de usuario (RF-11): nombre, apellidos,
 * teléfono, correo, rol y estado. {@link ControladorUsuarios} lo limpia y lo valida.
 *
 * @param correo puede estar vacío solo si el rol es {@link Rol#CLIENTE}
 */
public record DatosUsuario(String nombre, String apellidos, String telefono, String correo,
        Rol rol, EstadoCuenta estado) {
}
