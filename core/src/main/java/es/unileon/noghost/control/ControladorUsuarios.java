package es.unileon.noghost.control;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.CifradoClaves;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.GestorConexiones;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.persistencia.UsuarioDAO;
import es.unileon.noghost.usuarios.Administrador;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import es.unileon.noghost.usuarios.Rol;
import es.unileon.noghost.usuarios.ServicioAuditoria;
import es.unileon.noghost.usuarios.Usuario;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Gestión de usuarios y roles (RF-11, CU-11): el objeto real del Proxy.
 *
 * <p>No comprueba permisos: de eso se encarga {@link ProxyAdministracion}, que es lo único que
 * recibe la vista. Aquí solo están las reglas del negocio: datos válidos, correo y teléfono sin
 * repetir y que nunca se quede el sistema sin un administrador activo.
 */
public class ControladorUsuarios implements OperacionesUsuarios {

    static final String FALTA_NOMBRE = "Escribe el nombre.";
    static final String TELEFONO_NO_VALIDO =
            "Escribe un teléfono de 9 cifras que empiece por 6, 7, 8 o 9.";
    static final String CORREO_NO_VALIDO = "Escribe un correo válido, por ejemplo ana@correo.es.";
    static final String CORREO_OBLIGATORIO =
            "Los empleados y administradores necesitan un correo para entrar.";
    static final String FALTA_ROL = "Elige el rol.";
    static final String FALTA_ESTADO = "Elige el estado: «Activa» o «Inactiva».";
    static final String CORREO_OCUPADO = "Ese correo ya es de otro usuario.";
    static final String TELEFONO_OCUPADO = "Ese teléfono ya es de otro usuario.";
    static final String NO_EXISTE = "Ese usuario no existe.";
    static final String YA_DE_BAJA = "Ese usuario ya está dado de baja.";
    static final String ULTIMO_ADMINISTRADOR =
            "No se puede: es el único administrador activo y el sistema se quedaría sin "
            + "ninguno. Nombra antes a otro administrador.";

    /** Tipos de acción en la auditoría (RF-17). */
    static final String ALTA = "USUARIO_ALTA";
    static final String MODIFICACION = "USUARIO_MODIFICADO";
    static final String BAJA = "USUARIO_BAJA";
    static final String REACTIVACION = "USUARIO_REACTIVADO";

    static final int LONGITUD_CLAVE_PROVISIONAL = 10;
    private static final String LETRAS = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String CIFRAS = "23456789";
    private static final Pattern TELEFONO = Pattern.compile("[6789]\\d{8}");
    private static final Pattern CORREO =
            Pattern.compile("[^@\\s]+@[^@\\s]+\\.[A-Za-z]{2,}");

    /** Cómo se ejecuta una transacción: en la app, con {@link GestorConexiones}. */
    @FunctionalInterface
    interface Transaccion {
        <T> T ejecutar(Supplier<T> operacion);
    }

    private final UsuarioDAO usuarioDAO;
    private final ServicioAuditoria auditoria;
    private final Transaccion transaccion;
    private final Clock reloj;
    private final Supplier<String> generadorClaves;

    public ControladorUsuarios() {
        this(new UsuarioDAO(), ServicioAuditoria.getInstancia(),
                GestorConexiones.getInstancia()::enTransaccion, Clock.systemDefaultZone(),
                ControladorUsuarios::claveProvisional);
    }

    /** Para los tests: DAO falso, transacción directa, reloj fijo y claves conocidas. */
    ControladorUsuarios(UsuarioDAO usuarioDAO, ServicioAuditoria auditoria,
            Transaccion transaccion, Clock reloj, Supplier<String> generadorClaves) {
        this.usuarioDAO = Objects.requireNonNull(usuarioDAO, "usuarioDAO");
        this.auditoria = Objects.requireNonNull(auditoria, "auditoria");
        this.transaccion = Objects.requireNonNull(transaccion, "transaccion");
        this.reloj = Objects.requireNonNull(reloj, "reloj");
        this.generadorClaves = Objects.requireNonNull(generadorClaves, "generadorClaves");
    }

    @Override
    public List<FichaUsuario> listar(String filtro) {
        return usuarioDAO.listar(filtro).stream().map(FichaUsuario::de).toList();
    }

    @Override
    public FichaUsuario detalle(long idUsuario) {
        return FichaUsuario.de(buscar(idUsuario));
    }

    @Override
    public AltaUsuario crear(DatosUsuario datos) {
        DatosUsuario limpios = validar(datos, null);
        String clave = generadorClaves.get();
        Usuario nuevo = construir(null, limpios, false, CifradoClaves.cifrar(clave),
                LocalDate.now(reloj), null);
        transaccion.ejecutar(() -> {
            usuarioDAO.guardar(nuevo);
            auditoria.registrarCambio(ALTA, entidad(nuevo), null, describir(nuevo), null);
            return nuevo;
        });
        return new AltaUsuario(FichaUsuario.de(nuevo), clave);
    }

    @Override
    public FichaUsuario editar(long idUsuario, DatosUsuario datos) {
        DatosUsuario limpios = validar(datos, idUsuario);
        Usuario guardado = transaccion.ejecutar(() -> {
            Usuario actual = buscar(idUsuario);
            String antes = describir(actual);
            boolean reactiva = actual.getEstado() == EstadoCuenta.BAJA
                    && limpios.estado() != EstadoCuenta.BAJA;
            comprobarQueQuedaAdministrador(actual, limpios.rol(), limpios.estado());
            Usuario cambiado = actual.getRol() == limpios.rol()
                    ? actual
                    : construir(actual.getId(), limpios, actual.isCorreoVerificado(),
                            actual.getHashClave(), actual.getFechaAlta(), actual);
            cambiado.actualizarDatos(limpios.nombre(), limpios.apellidos(),
                    limpios.telefono(), limpios.correo());
            cambiado.setEstado(limpios.estado());
            usuarioDAO.guardar(cambiado);
            auditoria.registrarCambio(reactiva ? REACTIVACION : MODIFICACION,
                    entidad(cambiado), antes, describir(cambiado), null);
            return cambiado;
        });
        return FichaUsuario.de(guardado);
    }

    @Override
    public FichaUsuario darDeBaja(long idUsuario) {
        Usuario guardado = transaccion.ejecutar(() -> {
            Usuario actual = buscar(idUsuario);
            if (actual.getEstado() == EstadoCuenta.BAJA) {
                throw new ReglaNegocioException(YA_DE_BAJA);
            }
            String antes = describir(actual);
            comprobarQueQuedaAdministrador(actual, actual.getRol(), EstadoCuenta.BAJA);
            actual.setEstado(EstadoCuenta.BAJA);
            usuarioDAO.guardar(actual);
            auditoria.registrarCambio(BAJA, entidad(actual), antes, describir(actual), null);
            return actual;
        });
        return FichaUsuario.de(guardado);
    }

    /**
     * RF-11 punto 5: rechaza el cambio si el usuario es un administrador activo, deja de serlo
     * (cambia de rol, se desactiva o se da de baja) y no hay otro administrador activo.
     */
    private void comprobarQueQuedaAdministrador(Usuario actual, Rol rolNuevo,
            EstadoCuenta estadoNuevo) {
        boolean eraAdministradorActivo =
                actual.getRol() == Rol.ADMINISTRADOR && actual.estaActiva();
        boolean siguiendoLoSiendo =
                rolNuevo == Rol.ADMINISTRADOR && estadoNuevo == EstadoCuenta.ACTIVA;
        if (eraAdministradorActivo && !siguiendoLoSiendo
                && usuarioDAO.contarAdministradoresActivos() <= 1) {
            throw new ReglaNegocioException(ULTIMO_ADMINISTRADOR);
        }
    }

    /** RF-11 punto 4: formato de los datos y que el correo y el teléfono no sean de otro. */
    private DatosUsuario validar(DatosUsuario datos, Long idPropio) {
        Objects.requireNonNull(datos, "datos");
        String nombre = limpiar(datos.nombre());
        String apellidos = limpiar(datos.apellidos());
        String telefono = ControladorRegistro.normalizarTelefono(datos.telefono());
        String correo = limpiar(datos.correo()).toLowerCase(Locale.ROOT);

        if (nombre.isEmpty()) {
            throw new ReglaNegocioException(FALTA_NOMBRE);
        }
        if (datos.rol() == null) {
            throw new ReglaNegocioException(FALTA_ROL);
        }
        if (datos.estado() == null) {
            throw new ReglaNegocioException(FALTA_ESTADO);
        }
        if (!TELEFONO.matcher(telefono).matches()) {
            throw new ReglaNegocioException(TELEFONO_NO_VALIDO);
        }
        if (correo.isEmpty() && datos.rol() != Rol.CLIENTE) {
            throw new ReglaNegocioException(CORREO_OBLIGATORIO);
        }
        if (!correo.isEmpty() && !CORREO.matcher(correo).matches()) {
            throw new ReglaNegocioException(CORREO_NO_VALIDO);
        }
        if (!correo.isEmpty() && esDeOtro(usuarioDAO.buscarPorCorreo(correo), idPropio)) {
            throw new ReglaNegocioException(CORREO_OCUPADO);
        }
        if (esDeOtro(usuarioDAO.buscarPorTelefono(telefono), idPropio)) {
            throw new ReglaNegocioException(TELEFONO_OCUPADO);
        }
        return new DatosUsuario(nombre, apellidos, telefono, correo.isEmpty() ? null : correo,
                datos.rol(), datos.estado());
    }

    private static boolean esDeOtro(Optional<Usuario> encontrado, Long idPropio) {
        return encontrado.isPresent() && !encontrado.get().getId().equals(idPropio);
    }

    private Usuario buscar(long idUsuario) {
        return usuarioDAO.buscarPorId(idUsuario)
                .orElseThrow(() -> new ReglaNegocioException(NO_EXISTE));
    }

    /**
     * Crea el objeto de la clase del rol. Si cambia el rol de alguien que ya existe, se crea
     * uno nuevo con el mismo id, contraseña y fecha de alta: cada rol es una clase distinta.
     */
    private static Usuario construir(Long id, DatosUsuario d, boolean verificado, String hash,
            LocalDate alta, Usuario anterior) {
        return switch (d.rol()) {
            case ADMINISTRADOR -> new Administrador(id, d.nombre(), d.apellidos(), d.telefono(),
                    d.correo(), verificado, hash, d.estado(), alta);
            case EMPLEADO -> new Empleado(id, d.nombre(), d.apellidos(), d.telefono(),
                    d.correo(), verificado, hash, d.estado(), alta);
            case CLIENTE -> anterior instanceof Cliente c
                    ? new Cliente(id, d.nombre(), d.apellidos(), d.telefono(), d.correo(),
                            verificado, hash, d.estado(), alta, c.getCanalAlta(),
                            c.isAvisosHuecos())
                    : new Cliente(id, d.nombre(), d.apellidos(), d.telefono(), d.correo(),
                            verificado, hash, d.estado(), alta,
                            anterior == null ? Canal.PRESENCIAL : null, false);
        };
    }

    /** Lo que queda en la auditoría: nunca el hash de la contraseña. */
    static String describir(Usuario u) {
        return "rol=" + u.getRol() + ", estado=" + u.getEstado() + ", nombre="
                + u.getNombreCompleto() + ", teléfono=" + u.getTelefono() + ", correo="
                + (u.getCorreo() == null ? "-" : u.getCorreo());
    }

    private static String entidad(Usuario u) {
        return "usuario:" + u.getId();
    }

    /**
     * Contraseña provisional de 10 caracteres con letras y cifras (cumple la regla de RF-06).
     * Sin letras ni cifras que se confundan al dictarla (0/O, 1/l/I).
     */
    static String claveProvisional() {
        SecureRandom azar = new SecureRandom();
        List<Character> caracteres = new ArrayList<>();
        for (int i = 0; i < LONGITUD_CLAVE_PROVISIONAL - 2; i++) {
            caracteres.add(LETRAS.charAt(azar.nextInt(LETRAS.length())));
        }
        for (int i = 0; i < 2; i++) {
            caracteres.add(CIFRAS.charAt(azar.nextInt(CIFRAS.length())));
        }
        Collections.shuffle(caracteres, azar);
        StringBuilder clave = new StringBuilder();
        caracteres.forEach(clave::append);
        return clave.toString();
    }

    private static String limpiar(String texto) {
        return texto == null ? "" : texto.strip();
    }
}
