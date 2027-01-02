package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.persistencia.AuditoriaDAOEnMemoria;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.usuarios.Administrador;
import es.unileon.noghost.usuarios.Empleado;
import es.unileon.noghost.usuarios.RegistroAuditoria;
import es.unileon.noghost.usuarios.Rol;
import es.unileon.noghost.usuarios.ServicioAuditoria;
import es.unileon.noghost.usuarios.SesionUsuario;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/** Patrón Proxy: solo deja pasar al objeto real a quien tiene el permiso USUARIO_GESTIONAR. */
class ProxyAdministracionTest {

    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2026-12-30T10:00:00Z"), ZoneId.of("Europe/Madrid"));
    private static final LocalDate HOY = LocalDate.of(2026, 12, 30);
    private static final FichaUsuario FICHA = new FichaUsuario(7L, "Luis", "Pérez",
            "611222333", "luis@correo.es", false, Rol.EMPLEADO, EstadoCuenta.ACTIVA, HOY);
    private static final DatosUsuario DATOS = new DatosUsuario("Luis", "Pérez", "611222333",
            "luis@correo.es", Rol.EMPLEADO, EstadoCuenta.ACTIVA);

    private final SesionUsuario sesion = SesionUsuario.getInstancia();
    private final AuditoriaDAOEnMemoria registros = new AuditoriaDAOEnMemoria();
    private final ServicioAuditoria auditoria = new ServicioAuditoria(registros, sesion, RELOJ) {
    };
    private final RealQueApunta real = new RealQueApunta();
    private final ProxyAdministracion proxy =
            new ProxyAdministracion(real, real, sesion, auditoria);

    @AfterEach
    void sinSesion() {
        sesion.cerrar();
    }

    @Test
    void unAdministradorLlegaAlObjetoRealEnTodasLasOperaciones() {
        entraAdministrador();

        assertEquals(List.of(FICHA), proxy.listar("luis"));
        assertEquals(FICHA, proxy.detalle(7L));
        assertEquals("Clave1234", proxy.crear(DATOS).claveProvisional());
        assertEquals(FICHA, proxy.editar(7L, DATOS));
        assertEquals(FICHA, proxy.darDeBaja(7L));

        assertEquals(List.of("listar luis", "detalle 7", "crear", "editar 7", "baja 7"),
                real.llamadas);
        assertTrue(registros.registros.isEmpty(), "El Proxy solo audita los rechazos");
        assertTrue(proxy.puedeGestionarUsuarios());
    }

    @Test
    void unEmpleadoNoLlegaAlObjetoRealYElIntentoQuedaAuditado() {
        sesion.iniciar(new Empleado(2L, "Eva", "Empleada", "600000002", "e@noghost.local",
                true, null, EstadoCuenta.ACTIVA, HOY), Set.of("AGENDA_VER"));

        ReglaNegocioException e = assertThrows(ReglaNegocioException.class,
                () -> proxy.darDeBaja(1L));

        assertEquals(ProxyAdministracion.SIN_PERMISO, e.getMessage());
        assertTrue(real.llamadas.isEmpty(), "El objeto real no se ha llamado");
        RegistroAuditoria registro = registros.ultimo();
        assertEquals(ProxyAdministracion.ACCESO_DENEGADO, registro.tipoAccion());
        assertEquals("usuario:1", registro.entidadAfectada());
        assertEquals(2L, registro.idEjecutor());
        assertEquals(RegistroAuditoria.RECHAZADO, registro.resultado());
        assertFalse(proxy.puedeGestionarUsuarios());
    }

    @Test
    void sinPermisoSeRechazanTodasLasOperaciones() {
        sesion.iniciar(new Empleado(2L, "Eva", "Empleada", "600000002", "e@noghost.local",
                true, null, EstadoCuenta.ACTIVA, HOY), Set.of());

        List<Executable> operaciones = List.of(
                () -> proxy.listar(""),
                () -> proxy.detalle(7L),
                () -> proxy.crear(DATOS),
                () -> proxy.editar(7L, DATOS),
                () -> proxy.darDeBaja(7L));
        for (Executable operacion : operaciones) {
            assertThrows(ReglaNegocioException.class, operacion);
        }
        assertTrue(real.llamadas.isEmpty());
        assertEquals(5, registros.registros.size());
    }

    @Test
    void perdonarExigeDeudaPerdonarYNoBastaConGestionarUsuarios() {
        sesion.iniciar(new Administrador(1L, "Ana", "Admin", "600000001", "a@noghost.local",
                true, null, EstadoCuenta.ACTIVA, HOY), Set.of("USUARIO_GESTIONAR"));

        assertThrows(ReglaNegocioException.class, () -> proxy.perdonar(5L, "Hospital"));
        assertTrue(real.llamadas.isEmpty());
        assertEquals("cita:5", registros.ultimo().entidadAfectada());

        sesion.iniciar(new Administrador(1L, "Ana", "Admin", "600000001", "a@noghost.local",
                true, null, EstadoCuenta.ACTIVA, HOY), Set.of("DEUDA_PERDONAR"));
        proxy.perdonar(5L, "Hospital");
        assertEquals(List.of("perdonar 5"), real.llamadas);
    }

    @Test
    void sinSesionSeRechazaYSeAuditaSinEjecutor() {
        ReglaNegocioException e = assertThrows(ReglaNegocioException.class,
                () -> proxy.listar(""));

        assertEquals(ProxyAdministracion.SIN_SESION, e.getMessage());
        assertTrue(real.llamadas.isEmpty());
        assertNull(registros.ultimo().idEjecutor());
        assertEquals(RegistroAuditoria.RECHAZADO, registros.ultimo().resultado());
    }

    @Test
    void losErroresDelObjetoRealLleganTalCualALaVista() {
        entraAdministrador();
        real.fallo = new ReglaNegocioException(ControladorUsuarios.ULTIMO_ADMINISTRADOR);

        ReglaNegocioException e = assertThrows(ReglaNegocioException.class,
                () -> proxy.darDeBaja(1L));

        assertEquals(ControladorUsuarios.ULTIMO_ADMINISTRADOR, e.getMessage());
    }

    private void entraAdministrador() {
        sesion.iniciar(new Administrador(1L, "Ana", "Admin", "600000001", "a@noghost.local",
                true, null, EstadoCuenta.ACTIVA, HOY), Set.of("USUARIO_GESTIONAR"));
    }

    /** Objeto real falso: apunta cada llamada para ver si el Proxy la dejó pasar. */
    private static final class RealQueApunta
            implements OperacionesUsuarios, OperacionesAdministracion {

        private final List<String> llamadas = new ArrayList<>();
        private RuntimeException fallo;

        @Override
        public List<FichaUsuario> listar(String filtro) {
            llamadas.add("listar " + filtro);
            return List.of(FICHA);
        }

        @Override
        public FichaUsuario detalle(long idUsuario) {
            llamadas.add("detalle " + idUsuario);
            return FICHA;
        }

        @Override
        public AltaUsuario crear(DatosUsuario datos) {
            llamadas.add("crear");
            return new AltaUsuario(FICHA, "Clave1234");
        }

        @Override
        public FichaUsuario editar(long idUsuario, DatosUsuario datos) {
            llamadas.add("editar " + idUsuario);
            return FICHA;
        }

        @Override
        public FichaUsuario darDeBaja(long idUsuario) {
            if (fallo != null) {
                throw fallo;
            }
            llamadas.add("baja " + idUsuario);
            return FICHA;
        }

        @Override
        public Cita perdonar(long idCita, String justificacion) {
            llamadas.add("perdonar " + idCita);
            return null;
        }
    }
}
