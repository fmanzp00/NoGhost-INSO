package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.CifradoClaves;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.persistencia.AuditoriaDAOEnMemoria;
import es.unileon.noghost.persistencia.ConsentimientoDAO;
import es.unileon.noghost.persistencia.UsuarioDAO;
import es.unileon.noghost.usuarios.Administrador;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.ConsentimientoRGPD;
import es.unileon.noghost.usuarios.Empleado;
import es.unileon.noghost.usuarios.RegistroAuditoria;
import es.unileon.noghost.usuarios.Rol;
import es.unileon.noghost.usuarios.ServicioAuditoria;
import es.unileon.noghost.usuarios.SesionUsuario;
import es.unileon.noghost.usuarios.Usuario;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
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

/** Inicio de sesión, privacidad y cierre con DAO falsos: no necesita la base de datos. */
class ControladorAccesoTest {

    private static final String CLAVE = "Secreta123!";
    /** Se calcula una vez: bcrypt tarda unos 0,2 s cada vez. */
    private static final String HASH = CifradoClaves.cifrar(CLAVE);
    private static final LocalDate HOY = LocalDate.of(2026, 12, 27);

    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2026-12-27T09:30:00Z"), ZoneId.of("Europe/Madrid"));

    private final SesionUsuario sesion = SesionUsuario.getInstancia();
    private final UsuarioDAOFalso dao = new UsuarioDAOFalso();
    private final ConsentimientoDAOFalso consentimientos = new ConsentimientoDAOFalso();
    private final AuditoriaDAOEnMemoria registros = new AuditoriaDAOEnMemoria();
    private final ServicioAuditoria auditoria = new ServicioAuditoria(registros, sesion, RELOJ) {
    };
    private final ControladorAcceso controlador =
            new ControladorAcceso(dao, consentimientos, sesion, auditoria, RELOJ, false);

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
    void unClienteQueNoHaAceptadoLaPrivacidadDebeAceptarlaAlEntrar() {
        controlador.iniciarSesion("cliente@noghost.local", CLAVE);

        assertTrue(controlador.debeAceptarCondiciones());
    }

    @Test
    void aUnClienteQueYaLaAceptoNoSeLePideOtraVez() {
        consentimientos.aceptados.put(4L,
                new ConsentimientoRGPD(LocalDateTime.now(RELOJ), Canal.TELEGRAM, false));
        controlador.iniciarSesion("cliente@noghost.local", CLAVE);

        assertFalse(controlador.debeAceptarCondiciones());
    }

    @Test
    void aEmpleadosYAdministradoresNoSeLesPide() {
        controlador.iniciarSesion("empleado@noghost.local", CLAVE);
        assertFalse(controlador.debeAceptarCondiciones());

        controlador.iniciarSesion("admin@noghost.local", CLAVE);
        assertFalse(controlador.debeAceptarCondiciones());
    }

    @Test
    void aceptarGuardaElConsentimientoConFechaHoraYCanal() {
        controlador.iniciarSesion("cliente@noghost.local", CLAVE);

        controlador.aceptarCondiciones(true);

        ConsentimientoRGPD guardado = consentimientos.aceptados.get(4L);
        assertEquals(LocalDateTime.of(2026, 12, 27, 10, 30), guardado.fechaHora());
        assertEquals(Canal.ESCRITORIO, guardado.canal());
        assertFalse(guardado.condicionesCargo());
        assertFalse(controlador.debeAceptarCondiciones());
    }

    @Test
    void sinMarcarLaCasillaNoSeGuardaNada() {
        controlador.iniciarSesion("cliente@noghost.local", CLAVE);

        ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
                () -> controlador.aceptarCondiciones(false));

        assertEquals(ControladorAcceso.SIN_ACEPTAR, error.getMessage());
        assertTrue(consentimientos.aceptados.isEmpty());
        assertTrue(controlador.debeAceptarCondiciones());
    }

    @Test
    void conElPagoActivoElConsentimientoIncluyeElCargo() {
        ControladorAcceso conPago =
                new ControladorAcceso(dao, consentimientos, sesion, auditoria, RELOJ, true);
        conPago.iniciarSesion("cliente@noghost.local", CLAVE);

        conPago.aceptarCondiciones(true);

        assertTrue(conPago.incluyeCondicionesDeCargo());
        assertTrue(consentimientos.aceptados.get(4L).condicionesCargo());
    }

    @Test
    void cadaInicioDeSesionQuedaEnLaAuditoriaConSuUsuario() {
        controlador.iniciarSesion("admin@noghost.local", CLAVE);

        RegistroAuditoria registro = registros.ultimo();
        assertEquals(ControladorAcceso.INICIO_SESION, registro.tipoAccion());
        assertEquals("usuario:1", registro.entidadAfectada());
        assertEquals(1L, registro.idEjecutor());
        assertEquals(RegistroAuditoria.CORRECTO, registro.resultado());
        assertEquals(LocalDateTime.of(2026, 12, 27, 10, 30), registro.fechaHora());
    }

    @Test
    void losAccesosFallidosQuedanRechazadosSinSaberQuienLoIntento() {
        assertThrows(ReglaNegocioException.class,
                () -> controlador.iniciarSesion("admin@noghost.local", "otra"));
        assertThrows(ReglaNegocioException.class,
                () -> controlador.iniciarSesion("nadie@noghost.local", CLAVE));
        assertThrows(ReglaNegocioException.class,
                () -> controlador.iniciarSesion("baja@noghost.local", CLAVE));

        assertEquals(3, registros.registros.size());
        registros.registros.forEach(r -> {
            assertEquals(RegistroAuditoria.RECHAZADO, r.resultado());
            assertEquals(null, r.idEjecutor());
        });
        assertEquals("usuario:1", registros.registros.get(0).entidadAfectada());
        assertEquals("contraseña incorrecta", registros.registros.get(0).justificacion());
        assertEquals("usuario:desconocido", registros.registros.get(1).entidadAfectada());
        assertEquals("cuenta BAJA", registros.registros.get(2).justificacion());
    }

    @Test
    void laAuditoriaNoGuardaNiElCorreoNiLaContrasenaEscritos() {
        assertThrows(ReglaNegocioException.class,
                () -> controlador.iniciarSesion("nadie@noghost.local", "ClaveMala99"));

        RegistroAuditoria r = registros.ultimo();
        String todo = String.join("|", r.entidadAfectada(), String.valueOf(r.valorAnterior()),
                String.valueOf(r.valorNuevo()), String.valueOf(r.justificacion()));
        assertFalse(todo.contains("nadie@noghost.local") || todo.contains("ClaveMala99"), todo);
    }

    @Test
    void cerrarSesionQuedaEnLaAuditoria() {
        controlador.iniciarSesion("empleado@noghost.local", CLAVE);

        controlador.cerrarSesion();

        RegistroAuditoria registro = registros.ultimo();
        assertEquals(ControladorAcceso.CIERRE_SESION, registro.tipoAccion());
        assertEquals("usuario:2", registro.entidadAfectada());
        assertEquals(2L, registro.idEjecutor());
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
                        HASH, EstadoCuenta.BAJA, HOY),
                new Cliente(4L, "Carlos", "Cliente", "600000003", "cliente@noghost.local", true,
                        HASH, EstadoCuenta.ACTIVA, HOY, Canal.ESCRITORIO, false));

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

    /** Consentimientos en memoria, por id de usuario. */
    private static final class ConsentimientoDAOFalso extends ConsentimientoDAO {

        private final Map<Long, ConsentimientoRGPD> aceptados = new HashMap<>();

        @Override
        public boolean haAceptado(long idUsuario) {
            return aceptados.containsKey(idUsuario);
        }

        @Override
        public void guardar(long idUsuario, ConsentimientoRGPD consentimiento) {
            aceptados.put(idUsuario, consentimiento);
        }
    }
}
