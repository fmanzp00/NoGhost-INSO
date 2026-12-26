package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.CifradoClaves;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.persistencia.UsuarioDAO;
import es.unileon.noghost.usuarios.Administrador;
import es.unileon.noghost.usuarios.Empleado;
import es.unileon.noghost.usuarios.Rol;
import es.unileon.noghost.usuarios.SesionUsuario;
import es.unileon.noghost.usuarios.Usuario;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Inicio y cierre de sesión con un UsuarioDAO falso: no necesita la base de datos. */
class ControladorAccesoTest {

    private static final String CLAVE = "Secreta123!";
    /** Se calcula una vez: bcrypt tarda unos 0,2 s cada vez. */
    private static final String HASH = CifradoClaves.cifrar(CLAVE);
    private static final LocalDate HOY = LocalDate.of(2026, 12, 27);

    private final SesionUsuario sesion = SesionUsuario.getInstancia();
    private final UsuarioDAOFalso dao = new UsuarioDAOFalso();
    private final ControladorAcceso controlador = new ControladorAcceso(dao, sesion);

    @BeforeEach
    @AfterEach
    void sinSesion() {
        sesion.cerrar();
    }

    @Test
    void conCorreoYClaveCorrectosAbreLaSesionConLosPermisosDeSuRol() {
        Usuario usuario = controlador.iniciarSesion("admin@noghost.local", CLAVE);

        assertEquals(1L, usuario.getId());
        assertTrue(sesion.estaIniciada());
        assertSame(usuario, sesion.getUsuario());
        assertTrue(sesion.esAdministrador());
        assertTrue(sesion.tienePermiso("USUARIO_GESTIONAR"));
    }

    @Test
    void tambienSePuedeEntrarConElTelefono() {
        Usuario usuario = controlador.iniciarSesion(" 600 000 002 ", CLAVE);

        assertEquals(2L, usuario.getId());
        assertTrue(sesion.tienePermiso("AGENDA_VER"));
        assertFalse(sesion.tienePermiso("USUARIO_GESTIONAR"));
    }

    @Test
    void conLaClaveIncorrectaNoEntraYElAvisoNoDiceQueFalla() {
        ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
                () -> controlador.iniciarSesion("admin@noghost.local", "otra"));

        assertEquals(ControladorAcceso.CREDENCIALES_INCORRECTAS, error.getMessage());
        assertFalse(sesion.estaIniciada());
    }

    @Test
    void unUsuarioQueNoExisteRecibeElMismoAviso() {
        ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
                () -> controlador.iniciarSesion("nadie@noghost.local", CLAVE));

        assertEquals(ControladorAcceso.CREDENCIALES_INCORRECTAS, error.getMessage());
        assertFalse(sesion.estaIniciada());
    }

    @Test
    void unaCuentaInactivaNoEntraAunqueLaClaveSeaCorrecta() {
        ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
                () -> controlador.iniciarSesion("baja@noghost.local", CLAVE));

        assertEquals(ControladorAcceso.CUENTA_NO_ACTIVA, error.getMessage());
        assertFalse(sesion.estaIniciada());
    }

    @Test
    void siFaltaUnDatoDiceCualFalta() {
        assertEquals(ControladorAcceso.FALTA_IDENTIFICADOR, assertThrows(
                ReglaNegocioException.class, () -> controlador.iniciarSesion("  ", CLAVE))
                .getMessage());
        assertEquals(ControladorAcceso.FALTA_IDENTIFICADOR, assertThrows(
                ReglaNegocioException.class, () -> controlador.iniciarSesion(null, CLAVE))
                .getMessage());
        assertEquals(ControladorAcceso.FALTA_CLAVE, assertThrows(
                ReglaNegocioException.class,
                () -> controlador.iniciarSesion("admin@noghost.local", "")).getMessage());
    }

    @Test
    void cerrarSesionOlvidaAlUsuario() {
        controlador.iniciarSesion("admin@noghost.local", CLAVE);

        controlador.cerrarSesion();

        assertFalse(sesion.estaIniciada());
        assertFalse(sesion.tienePermiso("USUARIO_GESTIONAR"));
    }

    @Test
    void cerrarSinSesionNoFalla() {
        controlador.cerrarSesion();

        assertFalse(sesion.estaIniciada());
    }

    @Test
    void laContrasenaNuncaApareceEnElLog() {
        Logger log = Logger.getLogger(ControladorAcceso.class.getName());
        List<String> mensajes = new ArrayList<>();
        Handler captura = new Handler() {
            @Override
            public void publish(LogRecord registro) {
                mensajes.add(registro.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        log.addHandler(captura);
        try {
            controlador.iniciarSesion("admin@noghost.local", CLAVE);
            assertThrows(ReglaNegocioException.class,
                    () -> controlador.iniciarSesion("admin@noghost.local", "ClaveMala99"));
        } finally {
            log.removeHandler(captura);
        }

        assertEquals(2, mensajes.size());
        mensajes.forEach(m -> assertFalse(m.contains(CLAVE) || m.contains("ClaveMala99"), m));
    }

    /** Tres usuarios en memoria y los permisos de cada rol, sin base de datos. */
    private static final class UsuarioDAOFalso extends UsuarioDAO {

        private final List<Usuario> usuarios = List.of(
                new Administrador(1L, "Ana", "Admin", "600000001", "admin@noghost.local", true,
                        HASH, EstadoCuenta.ACTIVA, HOY),
                new Empleado(2L, "Eva", "Empleada", "600000002", "empleado@noghost.local", true,
                        HASH, EstadoCuenta.ACTIVA, HOY),
                new Empleado(3L, "Bea", "De Baja", "600000009", "baja@noghost.local", true,
                        HASH, EstadoCuenta.BAJA, HOY));

        private final Map<Rol, Set<String>> permisos = Map.of(
                Rol.ADMINISTRADOR, Set.of("AGENDA_VER", "USUARIO_GESTIONAR"),
                Rol.EMPLEADO, Set.of("AGENDA_VER"),
                Rol.CLIENTE, Set.of("CATALOGO_VER"));

        @Override
        public Optional<Usuario> buscarPorCorreo(String correo) {
            return usuarios.stream().filter(u -> correo.equals(u.getCorreo())).findFirst();
        }

        @Override
        public Optional<Usuario> buscarPorTelefono(String telefono) {
            return usuarios.stream().filter(u -> telefono.equals(u.getTelefono())).findFirst();
        }

        @Override
        public Set<String> cargarPermisos(Rol rol) {
            return permisos.get(rol);
        }
    }
}
