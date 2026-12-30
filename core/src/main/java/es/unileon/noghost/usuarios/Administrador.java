package es.unileon.noghost.usuarios;

import es.unileon.noghost.comunes.EstadoCuenta;
import java.time.LocalDate;

/**
 * Administrador: es un {@link Empleado} que además gestiona usuarios, configuración, auditoría,
 * promociones e informes (generalización del diagrama de clases).
 */
public class Administrador extends Empleado {

    public Administrador(Long id, String nombre, String apellidos, String telefono, String correo,
            boolean correoVerificado, String hashClave, EstadoCuenta estado, LocalDate fechaAlta) {
        super(id, nombre, apellidos, telefono, correo, correoVerificado, hashClave, estado,
                fechaAlta);
    }

    @Override
    public Rol getRol() {
        return Rol.ADMINISTRADOR;
    }

    @Override
    public boolean esAdministrador() {
        return true;
    }
}
