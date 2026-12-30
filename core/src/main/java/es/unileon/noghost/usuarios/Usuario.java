package es.unileon.noghost.usuarios;

import es.unileon.noghost.comunes.CifradoClaves;
import es.unileon.noghost.comunes.EstadoCuenta;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Persona con cuenta en NoGhost: {@link Cliente}, {@link Empleado} o {@link Administrador}.
 *
 * <p>Nunca guarda la contraseña: solo su hash bcrypt (ver {@link CifradoClaves}).
 */
public abstract class Usuario {

    private Long id;
    private String nombre;
    private String apellidos;
    private String telefono;
    private String correo;
    private boolean correoVerificado;
    private String hashClave;
    private EstadoCuenta estado;
    private final LocalDate fechaAlta;

    /**
     * @param id        {@code null} si aún no está guardado en la base de datos
     * @param correo    puede ser {@code null} (cliente dado de alta solo con teléfono)
     * @param hashClave puede ser {@code null} (cuenta sin contraseña todavía)
     */
    protected Usuario(Long id, String nombre, String apellidos, String telefono, String correo,
            boolean correoVerificado, String hashClave, EstadoCuenta estado, LocalDate fechaAlta) {
        this.id = id;
        this.nombre = requerido(nombre, "nombre");
        this.apellidos = apellidos == null ? "" : apellidos;
        this.telefono = requerido(telefono, "teléfono");
        this.correo = correo;
        this.correoVerificado = correoVerificado;
        this.hashClave = hashClave;
        this.estado = Objects.requireNonNull(estado, "estado");
        this.fechaAlta = Objects.requireNonNull(fechaAlta, "fechaAlta");
    }

    /** El rol que determina sus permisos. */
    public abstract Rol getRol();

    /** {@code true} si la contraseña es la suya. Sin contraseña guardada, siempre {@code false}. */
    public boolean comprobarClave(String clave) {
        return CifradoClaves.coincide(clave, hashClave);
    }

    /** Cambia la contraseña: guarda el hash de la nueva, nunca la contraseña. */
    public void cambiarClave(String nueva) {
        this.hashClave = CifradoClaves.cifrar(nueva);
    }

    public void verificarCorreo() {
        this.correoVerificado = true;
    }

    /**
     * RF-11: el administrador corrige los datos de contacto. Si el correo cambia, el nuevo
     * queda sin verificar.
     *
     * @param correo puede ser {@code null} (cliente sin correo)
     */
    public void actualizarDatos(String nombre, String apellidos, String telefono,
            String correo) {
        this.nombre = requerido(nombre, "nombre");
        this.apellidos = apellidos == null ? "" : apellidos;
        this.telefono = requerido(telefono, "teléfono");
        if (!Objects.equals(this.correo, correo)) {
            this.correo = correo;
            this.correoVerificado = false;
        }
    }

    /** Cambia el correo; el nuevo queda sin verificar. */
    protected void cambiarCorreo(String nuevo) {
        this.correo = requerido(nuevo, "correo");
        this.correoVerificado = false;
    }

    /** Guarda un hash ya calculado (por ejemplo, en el registro, que cifra antes de aceptar). */
    protected void asignarHashClave(String hash) {
        this.hashClave = requerido(hash, "hash de la contraseña");
    }

    /** Solo una cuenta activa puede iniciar sesión. */
    public boolean estaActiva() {
        return estado == EstadoCuenta.ACTIVA;
    }

    /** Lo asigna el DAO al guardar por primera vez. */
    public void asignarId(long nuevoId) {
        if (id != null) {
            throw new IllegalStateException("El usuario ya tiene id " + id);
        }
        this.id = nuevoId;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getApellidos() {
        return apellidos;
    }

    public String getTelefono() {
        return telefono;
    }

    public String getCorreo() {
        return correo;
    }

    public boolean isCorreoVerificado() {
        return correoVerificado;
    }

    public String getHashClave() {
        return hashClave;
    }

    public EstadoCuenta getEstado() {
        return estado;
    }

    public LocalDate getFechaAlta() {
        return fechaAlta;
    }

    public void setEstado(EstadoCuenta estado) {
        this.estado = Objects.requireNonNull(estado, "estado");
    }

    /** Nombre y apellidos, para mostrar. */
    public String getNombreCompleto() {
        return apellidos.isBlank() ? nombre : nombre + " " + apellidos;
    }

    /** Sin el hash de la contraseña, por si acaba en un log. */
    @Override
    public String toString() {
        return getClass().getSimpleName() + "[id=" + id + ", " + getNombreCompleto() + "]";
    }

    private static String requerido(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("Falta el " + campo + " del usuario");
        }
        return valor.strip();
    }
}
