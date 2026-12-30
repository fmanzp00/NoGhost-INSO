package es.unileon.noghost.usuarios;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.EstadoCuenta;
import java.time.LocalDate;

/** Cliente del local: reserva y consulta sus citas desde la app o desde Telegram. */
public class Cliente extends Usuario {

    /** Por dónde se dio de alta (puede ser {@code null} en datos antiguos). */
    private final Canal canalAlta;
    /** Si quiere avisos cuando se libera un hueco (RF-09). */
    private boolean avisosHuecos;

    public Cliente(Long id, String nombre, String apellidos, String telefono, String correo,
            boolean correoVerificado, String hashClave, EstadoCuenta estado, LocalDate fechaAlta,
            Canal canalAlta, boolean avisosHuecos) {
        super(id, nombre, apellidos, telefono, correo, correoVerificado, hashClave, estado,
                fechaAlta);
        this.canalAlta = canalAlta;
        this.avisosHuecos = avisosHuecos;
    }

    @Override
    public Rol getRol() {
        return Rol.CLIENTE;
    }

    public Canal getCanalAlta() {
        return canalAlta;
    }

    public boolean isAvisosHuecos() {
        return avisosHuecos;
    }

    public void setAvisosHuecos(boolean avisosHuecos) {
        this.avisosHuecos = avisosHuecos;
    }

    /** {@code true} si es una ficha creada en el local (RF-42) que aún no tiene contraseña. */
    public boolean esFichaDelLocal() {
        return getHashClave() == null;
    }

    /**
     * CU-06 4c: el cliente dado de alta en el local se registra él mismo. Su ficha (con sus
     * citas, su deuda y sus inasistencias) recibe el correo, sin verificar, y la contraseña.
     *
     * @param hashClave hash bcrypt de la contraseña, nunca la contraseña
     * @throws IllegalStateException si la ficha ya tenía contraseña
     */
    public void completarRegistro(String correo, String hashClave) {
        if (!esFichaDelLocal()) {
            throw new IllegalStateException("El cliente " + getId() + " ya tiene contraseña");
        }
        cambiarCorreo(correo);
        asignarHashClave(hashClave);
    }
}
