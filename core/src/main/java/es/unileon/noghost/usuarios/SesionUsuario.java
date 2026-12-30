package es.unileon.noghost.usuarios;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Set;

/**
 * Usuario que ha iniciado sesión en la aplicación de escritorio y los permisos de su rol.
 *
 * <p><b>Singleton:</b> en la app solo puede haber una sesión a la vez, así que hay una única
 * instancia, que se obtiene con {@link #getInstancia()}. Solo la usa la aplicación de escritorio:
 * en el bot no hay sesión, cada chat vinculado identifica a su cliente.
 *
 * <p>Uso desde otras partes de la app:
 * <pre>{@code
 * SesionUsuario sesion = SesionUsuario.getInstancia();
 * long idCliente = sesion.getUsuario().getId();
 * if (sesion.tienePermiso("AGENDA_VER")) { ... }
 * }</pre>
 */
public final class SesionUsuario {

    private static SesionUsuario instancia;

    private final Clock reloj;
    private Usuario usuario;
    private Set<String> permisos = Set.of();
    private LocalDateTime ultimaActividad;

    /**
     * De paquete y no privado para que los tests usen un reloj fijo. El resto del código usa
     * {@link #getInstancia()}.
     */
    SesionUsuario(Clock reloj) {
        this.reloj = Objects.requireNonNull(reloj, "reloj");
    }

    /** La única sesión de la aplicación. La crea la primera vez que se pide. */
    public static synchronized SesionUsuario getInstancia() {
        if (instancia == null) {
            instancia = new SesionUsuario(Clock.systemDefaultZone());
        }
        return instancia;
    }

    /** Abre la sesión de {@code usuario} con los permisos de su rol (tabla rol_permiso). */
    public synchronized void iniciar(Usuario usuario, Set<String> permisos) {
        this.usuario = Objects.requireNonNull(usuario, "usuario");
        this.permisos = Set.copyOf(permisos);
        this.ultimaActividad = LocalDateTime.now(reloj);
    }

    /** Cierra la sesión: olvida el usuario y sus permisos (RF-44). */
    public synchronized void cerrar() {
        usuario = null;
        permisos = Set.of();
        ultimaActividad = null;
    }

    public synchronized boolean estaIniciada() {
        return usuario != null;
    }

    /**
     * El usuario que ha iniciado sesión.
     *
     * @throws IllegalStateException si no hay ninguna sesión iniciada
     */
    public synchronized Usuario getUsuario() {
        if (usuario == null) {
            throw new IllegalStateException("No hay ninguna sesión iniciada");
        }
        return usuario;
    }

    /** {@code true} si el rol del usuario tiene ese permiso. Sin sesión, nunca. */
    public synchronized boolean tienePermiso(String permiso) {
        return usuario != null && permisos.contains(permiso);
    }

    /** Permisos del rol del usuario (vacío si no hay sesión). */
    public synchronized Set<String> getPermisos() {
        return permisos;
    }

    public synchronized boolean esAdministrador() {
        return usuario != null && usuario.getRol() == Rol.ADMINISTRADOR;
    }

    /** Anota que el usuario ha hecho algo, para el control de inactividad (RF-40). */
    public synchronized void registrarActividad() {
        if (usuario != null) {
            ultimaActividad = LocalDateTime.now(reloj);
        }
    }

    /** {@code true} si lleva más de {@code minutos} sin actividad, o si no hay sesión. */
    public synchronized boolean haExpirado(int minutos) {
        if (usuario == null) {
            return true;
        }
        return Duration.between(ultimaActividad, LocalDateTime.now(reloj)).toMinutes() >= minutos;
    }
}
