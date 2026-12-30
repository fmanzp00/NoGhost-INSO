package es.unileon.noghost.usuarios;

import es.unileon.noghost.comunes.EstadoCuenta;
import java.time.LocalDate;

/** Empleado del local: gestiona la agenda, las citas y la caja. */
public class Empleado extends Usuario {

    public Empleado(Long id, String nombre, String apellidos, String telefono, String correo,
            boolean correoVerificado, String hashClave, EstadoCuenta estado, LocalDate fechaAlta) {
        super(id, nombre, apellidos, telefono, correo, correoVerificado, hashClave, estado,
                fechaAlta);
    }

    @Override
    public Rol getRol() {
        return Rol.EMPLEADO;
    }

    public boolean esAdministrador() {
        return false;
    }
}
