package es.unileon.noghost.control;

import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.usuarios.Rol;
import es.unileon.noghost.usuarios.Usuario;
import java.time.LocalDate;

/**
 * Un usuario tal y como lo ve el administrador en la gestión de usuarios (RF-11). No lleva el
 * hash de la contraseña: la vista no lo necesita.
 */
public record FichaUsuario(long id, String nombre, String apellidos, String telefono,
        String correo, boolean correoVerificado, Rol rol, EstadoCuenta estado,
        LocalDate fechaAlta) {

    static FichaUsuario de(Usuario u) {
        return new FichaUsuario(u.getId(), u.getNombre(), u.getApellidos(), u.getTelefono(),
                u.getCorreo(), u.isCorreoVerificado(), u.getRol(), u.getEstado(),
                u.getFechaAlta());
    }

    /** Nombre y apellidos, para la tabla. */
    public String nombreCompleto() {
        return apellidos.isBlank() ? nombre : nombre + " " + apellidos;
    }
}
