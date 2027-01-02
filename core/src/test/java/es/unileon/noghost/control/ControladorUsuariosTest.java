package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.CifradoClaves;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.persistencia.AuditoriaDAOEnMemoria;
import es.unileon.noghost.persistencia.UsuarioDAO;
import es.unileon.noghost.usuarios.Administrador;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import es.unileon.noghost.usuarios.RegistroAuditoria;
import es.unileon.noghost.usuarios.Rol;
import es.unileon.noghost.usuarios.ServicioAuditoria;
import es.unileon.noghost.usuarios.SesionUsuario;
import es.unileon.noghost.usuarios.Usuario;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Gestión de usuarios (RF-11, CU-11) con un DAO falso: no necesita la base de datos. */
class ControladorUsuariosTest {

    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2026-12-30T10:00:00Z"), ZoneId.of("Europe/Madrid"));
    private static final LocalDate ALTA = LocalDate.of(2026, 12, 1);
    private static final String HASH = CifradoClaves.cifrar("Admin1234!");
    private static final String CLAVE = "Provisional7";

    private final SesionUsuario sesion = SesionUsuario.getInstancia();
    private final UsuarioDAOFalso usuarios = new UsuarioDAOFalso();
    private final AuditoriaDAOEnMemoria registros = new AuditoriaDAOEnMemoria();
    private final ServicioAuditoria auditoria = new ServicioAuditoria(registros, sesion, RELOJ) {
    };
    private int transacciones;
    private final ControladorUsuarios controlador = new ControladorUsuarios(usuarios, auditoria,
            new ControladorUsuarios.Transaccion() {
                @Override
                public <T> T ejecutar(java.util.function.Supplier<T> operacion) {
                    transacciones++;
                    return operacion.get();
                }
            }, RELOJ, () -> CLAVE);

    private final Administrador ana = new Administrador(1L, "Ana", "Admin", "600000001",
            "admin@noghost.local", true, HASH, EstadoCuenta.ACTIVA, ALTA);

    @BeforeEach
    void datosIniciales() {
        usuarios.anadir(ana);
        usuarios.anadir(new Empleado(2L, "Eva", "Empleada", "600000002",
                "empleado@noghost.local", true, HASH, EstadoCuenta.ACTIVA, ALTA));
        usuarios.anadir(new Cliente(3L, "Carlos", "Cliente", "600000003",
                "cliente@noghost.local", true, HASH, EstadoCuenta.ACTIVA, ALTA,
                Canal.ESCRITORIO, true));
        sesion.iniciar(ana, Set.of("USUARIO_GESTIONAR"));
    }

    @AfterEach
    void sinSesion() {
        sesion.cerrar();
    }

    @Test
    void crearUnEmpleadoLeDaUnaClaveProvisionalYElCorreoSinVerificar() {
        AltaUsuario alta = controlador.crear(new DatosUsuario("  Luis ", "Pérez",
                "+34 611 222 333", "Luis@Correo.ES", Rol.EMPLEADO, EstadoCuenta.ACTIVA));

        FichaUsuario ficha = alta.ficha();
        assertEquals(CLAVE, alta.claveProvisional());
        assertEquals("Luis", ficha.nombre());
        assertEquals("611222333", ficha.telefono());
        assertEquals("luis@correo.es", ficha.correo());
        assertFalse(ficha.correoVerificado());
        assertEquals(LocalDate.of(2026, 12, 30), ficha.fechaAlta());
        Usuario guardado = usuarios.buscarPorId(ficha.id()).orElseThrow();
        assertInstanceOf(Empleado.class, guardado);
        assertTrue(guardado.comprobarClave(CLAVE), "Se guarda el hash de la clave provisional");
        assertEquals(1, transacciones);
    }

    @Test
    void elAltaQuedaEnLaAuditoriaANombreDelAdministradorYSinLaClave() {
        AltaUsuario alta = controlador.crear(new DatosUsuario("Luis", "Pérez", "611222333",
                "luis@correo.es", Rol.EMPLEADO, EstadoCuenta.ACTIVA));

        RegistroAuditoria registro = registros.ultimo();
        assertEquals(ControladorUsuarios.ALTA, registro.tipoAccion());
        assertEquals("usuario:" + alta.ficha().id(), registro.entidadAfectada());
        assertEquals(1L, registro.idEjecutor());
        assertNull(registro.valorAnterior());
        assertTrue(registro.valorNuevo().contains("rol=EMPLEADO"));
        assertFalse(registro.valorNuevo().contains(CLAVE));
        assertFalse(registro.valorNuevo().contains("$2"), "Nunca el hash");
    }

    @Test
    void unClientePuedeNoTenerCorreoPeroUnEmpleadoNo() {
        AltaUsuario cliente = controlador.crear(new DatosUsuario("Marta", "", "611000111", " ",
                Rol.CLIENTE, EstadoCuenta.ACTIVA));
        assertNull(cliente.ficha().correo());
        assertEquals(Canal.PRESENCIAL,
                ((Cliente) usuarios.buscarPorId(cliente.ficha().id()).orElseThrow())
                        .getCanalAlta());

        ReglaNegocioException e = assertThrows(ReglaNegocioException.class,
                () -> controlador.crear(new DatosUsuario("Pepe", "", "611000222", "",
                        Rol.EMPLEADO, EstadoCuenta.ACTIVA)));
        assertEquals(ControladorUsuarios.CORREO_OBLIGATORIO, e.getMessage());
    }

    @Test
    void losDatosMalEscritosSeRechazanConUnMensajeClaro() {
        assertRechazo(ControladorUsuarios.FALTA_NOMBRE,
                new DatosUsuario(" ", "", "611222333", "a@b.es", Rol.EMPLEADO,
                        EstadoCuenta.ACTIVA));
        assertRechazo(ControladorUsuarios.TELEFONO_NO_VALIDO,
                new DatosUsuario("Luis", "", "12345", "a@b.es", Rol.EMPLEADO,
                        EstadoCuenta.ACTIVA));
        assertRechazo(ControladorUsuarios.CORREO_NO_VALIDO,
                new DatosUsuario("Luis", "", "611222333", "sin-arroba", Rol.EMPLEADO,
                        EstadoCuenta.ACTIVA));
        assertRechazo(ControladorUsuarios.FALTA_ROL,
                new DatosUsuario("Luis", "", "611222333", "a@b.es", null,
                        EstadoCuenta.ACTIVA));
        assertTrue(registros.registros.isEmpty(), "Un rechazo no se guarda ni se audita");
    }

    @Test
    void elCorreoYElTelefonoNoPuedenSerDeOtroUsuario() {
        assertRechazo(ControladorUsuarios.CORREO_OCUPADO,
                new DatosUsuario("Luis", "", "611222333", "EMPLEADO@noghost.local",
                        Rol.EMPLEADO, EstadoCuenta.ACTIVA));
        assertRechazo(ControladorUsuarios.TELEFONO_OCUPADO,
                new DatosUsuario("Luis", "", "600 000 003", "luis@correo.es", Rol.EMPLEADO,
                        EstadoCuenta.ACTIVA));
    }

    @Test
    void editarSusPropiosDatosNoChocaConsigoMismo() {
        FichaUsuario eva = controlador.editar(2L, new DatosUsuario("Eva María", "Empleada",
                "600000002", "empleado@noghost.local", Rol.EMPLEADO, EstadoCuenta.ACTIVA));

        assertEquals("Eva María", eva.nombre());
        assertTrue(eva.correoVerificado(), "El correo no ha cambiado: sigue verificado");
    }

    @Test
    void cambiarElCorreoLoDejaSinVerificar() {
        FichaUsuario eva = controlador.editar(2L, new DatosUsuario("Eva", "Empleada",
                "600000002", "eva@correo.es", Rol.EMPLEADO, EstadoCuenta.ACTIVA));

        assertEquals("eva@correo.es", eva.correo());
        assertFalse(eva.correoVerificado());
    }

    @Test
    void ascenderAUnEmpleadoLoConvierteEnAdministradorConSuMismaClave() {
        FichaUsuario eva = controlador.editar(2L, new DatosUsuario("Eva", "Empleada",
                "600000002", "empleado@noghost.local", Rol.ADMINISTRADOR, EstadoCuenta.ACTIVA));

        Usuario guardado = usuarios.buscarPorId(2L).orElseThrow();
        assertEquals(Rol.ADMINISTRADOR, eva.rol());
        assertInstanceOf(Administrador.class, guardado);
        assertTrue(guardado.comprobarClave("Admin1234!"));
        assertEquals(ALTA, guardado.getFechaAlta());
        RegistroAuditoria registro = registros.ultimo();
        assertEquals(ControladorUsuarios.MODIFICACION, registro.tipoAccion());
        assertTrue(registro.valorAnterior().contains("rol=EMPLEADO"));
        assertTrue(registro.valorNuevo().contains("rol=ADMINISTRADOR"));
    }

    @Test
    void elUnicoAdministradorActivoNoSePuedeDesactivarNiQuitarseElRolNiDarseDeBaja() {
        assertRechazoEdicion(new DatosUsuario("Ana", "Admin", "600000001",
                "admin@noghost.local", Rol.ADMINISTRADOR, EstadoCuenta.INACTIVA));
        assertRechazoEdicion(new DatosUsuario("Ana", "Admin", "600000001",
                "admin@noghost.local", Rol.EMPLEADO, EstadoCuenta.ACTIVA));
        ReglaNegocioException baja = assertThrows(ReglaNegocioException.class,
                () -> controlador.darDeBaja(1L));

        assertEquals(ControladorUsuarios.ULTIMO_ADMINISTRADOR, baja.getMessage());
        assertEquals(EstadoCuenta.ACTIVA, usuarios.buscarPorId(1L).orElseThrow().getEstado());
        assertTrue(registros.registros.isEmpty());
    }

    @Test
    void conOtroAdministradorActivoSiSePuedeDarDeBajaAlPrimero() {
        controlador.editar(2L, new DatosUsuario("Eva", "Empleada", "600000002",
                "empleado@noghost.local", Rol.ADMINISTRADOR, EstadoCuenta.ACTIVA));

        FichaUsuario ana = controlador.darDeBaja(1L);

        assertEquals(EstadoCuenta.BAJA, ana.estado());
    }

    @Test
    void darDeBajaNoBorraLaCuentaYQuedaAuditado() {
        FichaUsuario carlos = controlador.darDeBaja(3L);

        assertEquals(EstadoCuenta.BAJA, carlos.estado());
        assertTrue(usuarios.buscarPorId(3L).isPresent(), "Se conserva su historial");
        assertEquals(ControladorUsuarios.BAJA, registros.ultimo().tipoAccion());
        ReglaNegocioException otraVez = assertThrows(ReglaNegocioException.class,
                () -> controlador.darDeBaja(3L));
        assertEquals(ControladorUsuarios.YA_DE_BAJA, otraVez.getMessage());
    }

    @Test
    void unaCuentaDeBajaSePuedeReactivarYQuedaAuditado() {
        controlador.darDeBaja(3L);

        FichaUsuario carlos = controlador.editar(3L, new DatosUsuario("Carlos", "Cliente",
                "600000003", "cliente@noghost.local", Rol.CLIENTE, EstadoCuenta.ACTIVA));

        assertEquals(EstadoCuenta.ACTIVA, carlos.estado());
        assertTrue(usuarios.buscarPorId(3L).orElseThrow().estaActiva());
        assertEquals(ControladorUsuarios.REACTIVACION, registros.ultimo().tipoAccion());
        assertTrue(registros.ultimo().valorAnterior().contains("estado=BAJA"));
    }

    @Test
    void unClienteQueSigueSiendoClienteConservaComoSeDioDeAlta() {
        controlador.editar(3L, new DatosUsuario("Carlos", "Cliente", "600000003",
                "cliente@noghost.local", Rol.CLIENTE, EstadoCuenta.INACTIVA));

        Cliente carlos = (Cliente) usuarios.buscarPorId(3L).orElseThrow();
        assertEquals(Canal.ESCRITORIO, carlos.getCanalAlta());
        assertTrue(carlos.isAvisosHuecos());
        assertEquals(EstadoCuenta.INACTIVA, carlos.getEstado());
    }

    @Test
    void unUsuarioQueNoExisteDaUnAvisoClaro() {
        ReglaNegocioException e = assertThrows(ReglaNegocioException.class,
                () -> controlador.detalle(99L));
        assertEquals(ControladorUsuarios.NO_EXISTE, e.getMessage());
    }

    @Test
    void listarBuscaPorNombreTelefonoOCorreo() {
        assertEquals(3, controlador.listar("").size());
        assertEquals(List.of("Carlos"),
                controlador.listar("carl").stream().map(FichaUsuario::nombre).toList());
        assertEquals(List.of("Eva"),
                controlador.listar("600000002").stream().map(FichaUsuario::nombre).toList());
    }

    @Test
    void laClaveProvisionalCumpleLaReglaDeContrasenas() {
        for (int i = 0; i < 50; i++) {
            String clave = ControladorUsuarios.claveProvisional();
            assertEquals(ControladorUsuarios.LONGITUD_CLAVE_PROVISIONAL, clave.length());
            assertTrue(ControladorRegistro.esClaveValida(clave), clave);
        }
    }

    private void assertRechazo(String mensaje, DatosUsuario datos) {
        ReglaNegocioException e = assertThrows(ReglaNegocioException.class,
                () -> controlador.crear(datos));
        assertEquals(mensaje, e.getMessage());
    }

    private void assertRechazoEdicion(DatosUsuario datos) {
        ReglaNegocioException e = assertThrows(ReglaNegocioException.class,
                () -> controlador.editar(1L, datos));
        assertEquals(ControladorUsuarios.ULTIMO_ADMINISTRADOR, e.getMessage());
    }

    /** Usuarios en memoria. Los nuevos reciben ids desde el 100. */
    private static final class UsuarioDAOFalso extends UsuarioDAO {

        private final Map<Long, Usuario> porId = new HashMap<>();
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
        }

        @Override
        public List<Usuario> listar(String texto) {
            String t = texto.toLowerCase(Locale.ROOT);
            return porId.values().stream()
                    .filter(u -> (u.getNombreCompleto() + " " + u.getTelefono() + " "
                            + u.getCorreo()).toLowerCase(Locale.ROOT).contains(t))
                    .sorted(Comparator.comparing(Usuario::getId)).toList();
        }

        @Override
        public int contarAdministradoresActivos() {
            return (int) porId.values().stream()
                    .filter(u -> u.getRol() == Rol.ADMINISTRADOR && u.estaActiva()).count();
        }
    }
}
