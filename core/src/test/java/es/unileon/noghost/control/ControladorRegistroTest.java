package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Alta de clientes (RF-06, CU-06) con DAO falsos: no necesita la base de datos. */
class ControladorRegistroTest {

    private static final String CLAVE = "Secreta123";
    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2026-12-28T10:00:00Z"), ZoneId.of("Europe/Madrid"));
    private static final LocalDate AYER = LocalDate.of(2026, 12, 27);

    private final SesionUsuario sesion = SesionUsuario.getInstancia();
    private final UsuarioDAOFalso usuarios = new UsuarioDAOFalso();
    private final ConsentimientoDAOFalso consentimientos = new ConsentimientoDAOFalso();
    private final AuditoriaDAOEnMemoria registros = new AuditoriaDAOEnMemoria();
    private final ServicioAuditoria auditoria = new ServicioAuditoria(registros, sesion, RELOJ) {
    };
    private int transacciones;
    private final ControladorRegistro controlador = new ControladorRegistro(usuarios,
            consentimientos, sesion, auditoria, operacion -> {
                transacciones++;
                operacion.run();
            }, RELOJ, false);

    @BeforeEach
    @AfterEach
    void sinSesion() {
        sesion.cerrar();
    }

    @Test
    void comprobarNoGuardaNadaHastaQueAceptaLaPrivacidad() {
        SolicitudRegistro solicitud = comprobarLaura();

        assertEquals("laura@correo.es", solicitud.correo());
        assertEquals("611222333", solicitud.telefono());
        assertFalse(solicitud.completaFichaDelLocal());
        assertTrue(usuarios.guardados.isEmpty());
        assertTrue(consentimientos.aceptados.isEmpty());
        assertTrue(registros.registros.isEmpty());
    }

    @Test
    void laSolicitudLlevaElHashYNuncaLaContrasena() {
        SolicitudRegistro solicitud = comprobarLaura();

        assertNotEquals(CLAVE, solicitud.hashClave());
        assertTrue(CifradoClaves.coincide(CLAVE, solicitud.hashClave()));
        assertFalse(solicitud.toString().contains(solicitud.hashClave()));
    }

    @Test
    void registrarCreaElClienteConElCorreoSinVerificarYAbreSuSesion() {
        Cliente cliente = controlador.registrar(comprobarLaura());

        assertEquals(1, usuarios.guardados.size());
        assertEquals(100L, cliente.getId());
        assertEquals("Laura", cliente.getNombre());
        assertEquals("Gómez Ruiz", cliente.getApellidos());
        assertFalse(cliente.isCorreoVerificado());
        assertTrue(cliente.comprobarClave(CLAVE));
        assertEquals(EstadoCuenta.ACTIVA, cliente.getEstado());
        assertEquals(Canal.ESCRITORIO, cliente.getCanalAlta());
        assertEquals(LocalDate.of(2026, 12, 28), cliente.getFechaAlta());
        assertSame(cliente, sesion.getUsuario());
        assertTrue(sesion.tienePermiso("RESERVA_PROPIA"));
    }

    @Test
    void elConsentimientoYLaAuditoriaSeGuardanEnLaMismaTransaccion() {
        Cliente cliente = controlador.registrar(comprobarLaura());

        assertEquals(1, transacciones);
        ConsentimientoRGPD consentimiento = consentimientos.aceptados.get(cliente.getId());
        assertEquals(LocalDateTime.of(2026, 12, 28, 11, 0), consentimiento.fechaHora());
        assertEquals(Canal.ESCRITORIO, consentimiento.canal());
        RegistroAuditoria registro = registros.ultimo();
        assertEquals(ControladorRegistro.ALTA_CLIENTE, registro.tipoAccion());
        assertEquals("usuario:100", registro.entidadAfectada());
        assertEquals(100L, registro.idEjecutor());
        assertEquals("cuenta nueva", registro.valorNuevo());
    }

    @Test
    void cadaCampoMalEscritoDiceCualEs() {
        assertMensaje(ControladorRegistro.FALTA_NOMBRE,
                () -> controlador.comprobar(" ", "Gómez", "611222333", "a@b.es", CLAVE, CLAVE));
        assertMensaje(ControladorRegistro.FALTAN_APELLIDOS,
                () -> controlador.comprobar("Laura", "", "611222333", "a@b.es", CLAVE, CLAVE));
        assertMensaje(ControladorRegistro.TELEFONO_NO_VALIDO,
                () -> controlador.comprobar("Laura", "Gómez", "12345", "a@b.es", CLAVE, CLAVE));
        assertMensaje(ControladorRegistro.CORREO_NO_VALIDO,
                () -> controlador.comprobar("Laura", "Gómez", "611222333", "laura", CLAVE, CLAVE));
        assertMensaje(ControladorRegistro.CLAVE_DEBIL,
                () -> controlador.comprobar("Laura", "Gómez", "611222333", "a@b.es", "corta1",
                        "corta1"));
        assertMensaje(ControladorRegistro.CLAVE_DEBIL,
                () -> controlador.comprobar("Laura", "Gómez", "611222333", "a@b.es",
                        "sinnumeros", "sinnumeros"));
        assertMensaje(ControladorRegistro.CLAVES_DISTINTAS,
                () -> controlador.comprobar("Laura", "Gómez", "611222333", "a@b.es", CLAVE,
                        "Secreta124"));
    }

    @Test
    void elTelefonoAdmiteEspaciosYElPrefijo34() {
        SolicitudRegistro solicitud = controlador.comprobar("Laura", "Gómez", "+34 611 22 23 33",
                "LAURA@Correo.es ", CLAVE, CLAVE);

        assertEquals("611222333", solicitud.telefono());
        assertEquals("laura@correo.es", solicitud.correo());
    }

    @Test
    void unCorreoOUnTelefonoConCuentaNoSePuedenRepetir() {
        usuarios.anadir(new Empleado(2L, "Eva", "Empleada", "600000002", "eva@noghost.local",
                true, "hash", EstadoCuenta.ACTIVA, AYER));
        usuarios.anadir(new Cliente(3L, "Carlos", "Cliente", "600000003", "carlos@correo.es",
                false, "hash", EstadoCuenta.ACTIVA, AYER, Canal.TELEGRAM, false));

        assertMensaje(ControladorRegistro.CORREO_OCUPADO, () -> controlador.comprobar("Laura",
                "Gómez", "611222333", "eva@noghost.local", CLAVE, CLAVE));
        assertMensaje(ControladorRegistro.TELEFONO_OCUPADO, () -> controlador.comprobar("Laura",
                "Gómez", "600000003", "laura@correo.es", CLAVE, CLAVE));
        assertMensaje(ControladorRegistro.TELEFONO_OCUPADO, () -> controlador.comprobar("Eva",
                "Empleada", "600000002", "otra@correo.es", CLAVE, CLAVE));
    }

    @Test
    void unClienteDelLocalCompletaSuFichaEnVezDeCrearOtra() {
        Cliente ficha = new Cliente(7L, "José", "Martínez", "622333444", null, false, null,
                EstadoCuenta.ACTIVA, AYER, Canal.PRESENCIAL, false);
        usuarios.anadir(ficha);

        SolicitudRegistro solicitud = controlador.comprobar("jose", "MARTINEZ ", "622 333 444",
                "jose@correo.es", CLAVE, CLAVE);
        Cliente cliente = controlador.registrar(solicitud);

        assertTrue(solicitud.completaFichaDelLocal());
        assertEquals(7L, cliente.getId());
        assertEquals("José", cliente.getNombre());
        assertEquals("jose@correo.es", cliente.getCorreo());
        assertTrue(cliente.comprobarClave(CLAVE));
        assertEquals(Canal.PRESENCIAL, cliente.getCanalAlta());
        assertEquals(1, usuarios.guardados.size());
        assertEquals("ficha del local completada", registros.ultimo().valorNuevo());
    }

    @Test
    void siElNombreNoCoincideConLaFichaDelLocalNoSeCompleta() {
        usuarios.anadir(new Cliente(7L, "José", "Martínez", "622333444", null, false, null,
                EstadoCuenta.ACTIVA, AYER, Canal.PRESENCIAL, false));

        assertMensaje(ControladorRegistro.FICHA_NO_COINCIDE, () -> controlador.comprobar("Pedro",
                "Martínez", "622333444", "pedro@correo.es", CLAVE, CLAVE));
        assertTrue(usuarios.guardados.isEmpty());
    }

    @Test
    void siLaFichaSeCompletoMientrasTantoNoSeSobrescribe() {
        Cliente ficha = new Cliente(7L, "José", "Martínez", "622333444", null, false, null,
                EstadoCuenta.ACTIVA, AYER, Canal.PRESENCIAL, false);
        usuarios.anadir(ficha);
        SolicitudRegistro solicitud = controlador.comprobar("José", "Martínez", "622333444",
                "jose@correo.es", CLAVE, CLAVE);
        ficha.completarRegistro("otro@correo.es", CifradoClaves.cifrar("Otra12345"));

        assertMensaje(ControladorRegistro.TELEFONO_OCUPADO,
                () -> controlador.registrar(solicitud));
        assertEquals("otro@correo.es", ficha.getCorreo());
        assertFalse(sesion.estaIniciada());
    }

    @Test
    void laContrasenaValidaNecesitaLetrasNumerosYOchoCaracteres() {
        assertTrue(ControladorRegistro.esClaveValida("abcdefg1"));
        assertFalse(ControladorRegistro.esClaveValida("abcdefgh"));
        assertFalse(ControladorRegistro.esClaveValida("12345678"));
        assertFalse(ControladorRegistro.esClaveValida("abc12"));
        assertFalse(ControladorRegistro.esClaveValida(null));
    }

    @Test
    void laAuditoriaDelAltaNoGuardaLaContrasena() {
        controlador.registrar(comprobarLaura());

        RegistroAuditoria r = registros.ultimo();
        String todo = String.join("|", String.valueOf(r.valorAnterior()),
                String.valueOf(r.valorNuevo()), String.valueOf(r.justificacion()));
        assertFalse(todo.contains(CLAVE));
        assertNull(r.justificacion());
    }

    private SolicitudRegistro comprobarLaura() {
        return controlador.comprobar(" Laura ", "Gómez Ruiz", "611 222 333", "laura@correo.es",
                CLAVE, CLAVE);
    }

    private static void assertMensaje(String esperado, Runnable accion) {
        ReglaNegocioException error = assertThrows(ReglaNegocioException.class, accion::run);
        assertEquals(esperado, error.getMessage());
    }

    /** Usuarios en memoria. Los nuevos reciben ids desde el 100. */
    private static final class UsuarioDAOFalso extends UsuarioDAO {

        private final Map<Long, Usuario> porId = new HashMap<>();
        private final List<Usuario> guardados = new ArrayList<>();
        private long siguienteId = 100;

        void anadir(Usuario usuario) {
            porId.put(usuario.getId(), usuario);
        }

        @Override
        public Optional<Usuario> buscarPorCorreo(String correo) {
            return porId.values().stream().filter(u -> correo.equals(u.getCorreo())).findFirst();
        }

        @Override
        public Optional<Usuario> buscarPorTelefono(String telefono) {
            return porId.values().stream().filter(u -> telefono.equals(u.getTelefono()))
                    .findFirst();
        }

        @Override
        public Optional<Usuario> buscarPorId(long id) {
            return Optional.ofNullable(porId.get(id));
        }

        @Override
        public void guardar(Usuario usuario) {
            if (usuario.getId() == null) {
                usuario.asignarId(siguienteId++);
            }
            porId.put(usuario.getId(), usuario);
            guardados.add(usuario);
        }

        @Override
        public Set<String> cargarPermisos(Rol rol) {
            return rol == Rol.CLIENTE ? Set.of("RESERVA_PROPIA", "CATALOGO_VER") : Set.of();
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
