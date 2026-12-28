package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.negocio.Ausencia;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.negocio.Turno;
import es.unileon.noghost.persistencia.AuditoriaDAOEnMemoria;
import es.unileon.noghost.persistencia.ConsentimientoDAO;
import es.unileon.noghost.persistencia.UsuarioDAO;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.reservas.ClienteBloqueadoException;
import es.unileon.noghost.reservas.EstadoPendiente;
import es.unileon.noghost.reservas.EventoCita;
import es.unileon.noghost.reservas.FuenteDisponibilidad;
import es.unileon.noghost.reservas.GestorDisponibilidad;
import es.unileon.noghost.reservas.PublicadorEventos;
import es.unileon.noghost.reservas.TipoEvento;
import es.unileon.noghost.reservas.ValidadorAforo;
import es.unileon.noghost.reservas.ValidadorInasistencias;
import es.unileon.noghost.reservas.ValidadorTurno;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.ConsentimientoRGPD;
import es.unileon.noghost.usuarios.Empleado;
import es.unileon.noghost.usuarios.RegistroAuditoria;
import es.unileon.noghost.usuarios.ServicioAuditoria;
import es.unileon.noghost.usuarios.SesionUsuario;
import es.unileon.noghost.usuarios.Usuario;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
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

/** Reserva presencial o telefónica (RF-42, CU-42) con DAO falsos: no necesita la BD. */
class ControladorReservaPresencialTest {

    /** Lunes 28/12/2026 a las 10:00 en Madrid. */
    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2026-12-28T09:00:00Z"), ZoneId.of("Europe/Madrid"));
    private static final LocalDate HOY = LocalDate.of(2026, 12, 28);

    private final SesionUsuario sesion = SesionUsuario.getInstancia();
    private final UsuariosFalsos usuarios = new UsuariosFalsos();
    private final ConsentimientosFalsos consentimientos = new ConsentimientosFalsos();
    private final AuditoriaDAOEnMemoria registros = new AuditoriaDAOEnMemoria();
    private final ServicioAuditoria auditoria = new ServicioAuditoria(registros, sesion, RELOJ) {
    };
    private final Map<Long, Integer> faltas = new HashMap<>();
    private final List<Cita> citas = new ArrayList<>();
    private final List<EventoCita> eventos = new ArrayList<>();

    private final Empleado eva = new Empleado(2L, "Eva", "Empleada", "600000002",
            "empleado@noghost.local", true, "hash", EstadoCuenta.ACTIVA, HOY.minusDays(30));
    private final Cliente carlos = new Cliente(3L, "Carlos", "Cliente", "600000003",
            "cliente@noghost.local", true, "hash", EstadoCuenta.ACTIVA, HOY.minusDays(30),
            Canal.TELEGRAM, false);
    private final Servicio corte = new Servicio(1L, "Corte de pelo", 30, new BigDecimal("15.00"),
            true);

    private int transacciones;
    private ControladorReservaPresencial controlador;

    @BeforeEach
    void preparar() {
        usuarios.anadir(eva);
        usuarios.anadir(carlos);
        sesion.iniciar(eva, Set.of(ControladorReservaPresencial.PERMISO, "AGENDA_VER"));

        FuenteDisponibilidad fuente = new FuenteDisponibilidad() {
            @Override
            public List<Turno> turnosDe(long idEmpleado, DayOfWeek dia) {
                return idEmpleado == 2L
                        ? List.of(new Turno(dia, LocalTime.of(9, 0), LocalTime.of(14, 0)))
                        : List.of();
            }

            @Override
            public List<Ausencia> ausenciasDe(long idEmpleado, LocalDate fecha) {
                return List.of();
            }

            @Override
            public List<Cita> citasActivasDelDia(LocalDate fecha) {
                return citas.stream().filter(c -> c.getFranja().fecha().equals(fecha)).toList();
            }

            @Override
            public int obtenerAforo() {
                return 2;
            }
        };
        GestorDisponibilidad disponibilidad = new GestorDisponibilidad(fuente, 30);
        ValidadorInasistencias cadena =
                new ValidadorInasistencias(c -> faltas.getOrDefault(c.getId(), 0));
        cadena.enlazar(new ValidadorTurno(disponibilidad))
                .enlazar(new ValidadorAforo(disponibilidad));
        PublicadorEventos publicador = new PublicadorEventos();
        publicador.suscribir(eventos::add);
        ControladorReservas reservas = new ControladorReservas(disponibilidad, cadena,
                () -> List.of(corte), () -> List.of(eva), (cita, aforo) -> {
                    cita.asignarId(citas.size() + 1L);
                    citas.add(cita);
                    return true;
                }, cl -> List.of(), publicador, RELOJ);

        controlador = new ControladorReservaPresencial(usuarios, consentimientos,
                id -> faltas.getOrDefault(id, 0), reservas, sesion, auditoria,
                operacion -> {
                    transacciones++;
                    operacion.run();
                }, RELOJ, false);
    }

    @AfterEach
    void sinSesion() {
        sesion.cerrar();
    }

    @Test
    void unClienteNoPuedeHacerReservasDelLocal() {
        sesion.iniciar(carlos, Set.of("RESERVA_PROPIA"));

        assertMensaje(ControladorReservaPresencial.SIN_PERMISO,
                () -> controlador.buscarCliente("600000003"));
    }

    @Test
    void elTelefonoEncuentraLaFichaConSusInasistencias() {
        faltas.put(3L, 2);

        FichaCliente ficha = controlador.buscarCliente("600 00 00 03").orElseThrow();

        assertSame(carlos, ficha.cliente());
        assertEquals(2, ficha.inasistencias());
        assertFalse(ficha.estaBloqueado());
    }

    @Test
    void unTelefonoSinClienteNoEncuentraNada() {
        assertTrue(controlador.buscarCliente("611222333").isEmpty());
    }

    @Test
    void elTelefonoDeUnEmpleadoNoEsUnCliente() {
        assertMensaje(ControladorReservaPresencial.NO_ES_CLIENTE,
                () -> controlador.buscarCliente("600000002"));
        assertMensaje(ControladorReservaPresencial.TELEFONO_NO_VALIDO,
                () -> controlador.buscarCliente("1234"));
    }

    @Test
    void elAltaCreaLaFichaSinCorreoNiContrasenaConSuConsentimiento() {
        FichaCliente ficha = controlador.darDeAlta(" José ", "Martínez  López", "622 333 444",
                Canal.TELEFONICA, true);

        Cliente nuevo = ficha.cliente();
        assertEquals(100L, nuevo.getId());
        assertEquals("José", nuevo.getNombre());
        assertEquals("Martínez López", nuevo.getApellidos());
        assertEquals("622333444", nuevo.getTelefono());
        assertNull(nuevo.getCorreo());
        assertTrue(nuevo.esFichaDelLocal());
        assertEquals(Canal.TELEFONICA, nuevo.getCanalAlta());
        assertEquals(0, ficha.inasistencias());
        assertEquals(1, transacciones);
        assertEquals(Canal.TELEFONICA, consentimientos.aceptados.get(100L).canal());

        RegistroAuditoria registro = registros.ultimo();
        assertEquals(ControladorReservaPresencial.ALTA_CLIENTE, registro.tipoAccion());
        assertEquals("usuario:100", registro.entidadAfectada());
        assertEquals(2L, registro.idEjecutor());
    }

    @Test
    void sinConsentimientoNoSeGuardaNada() {
        assertMensaje(ControladorReservaPresencial.SIN_CONSENTIMIENTO,
                () -> controlador.darDeAlta("José", "Martínez", "622333444", Canal.PRESENCIAL,
                        false));
        assertMensaje(ControladorReservaPresencial.FALTA_NOMBRE,
                () -> controlador.darDeAlta(" ", "Martínez", "622333444", Canal.PRESENCIAL,
                        true));

        assertTrue(usuarios.guardados.isEmpty());
        assertTrue(consentimientos.aceptados.isEmpty());
        assertTrue(registros.registros.isEmpty());
    }

    @Test
    void noSePuedeDarDeAltaUnTelefonoQueYaTieneCliente() {
        assertMensaje(ControladorReservaPresencial.TELEFONO_OCUPADO,
                () -> controlador.darDeAlta("Otro", "Carlos", "600000003", Canal.PRESENCIAL,
                        true));
        assertTrue(usuarios.guardados.isEmpty());
    }

    @Test
    void conTresInasistenciasSeRechazaYQuedaEnLaAuditoria() {
        faltas.put(3L, 3);
        FichaCliente ficha = controlador.buscarCliente("600000003").orElseThrow();
        assertTrue(ficha.estaBloqueado());

        ClienteBloqueadoException error = assertThrows(ClienteBloqueadoException.class,
                () -> controlador.iniciarReserva(ficha, Canal.PRESENCIAL));

        assertEquals(3, error.getInasistencias());
        assertTrue(error.getMessage().contains("3 citas"));
        RegistroAuditoria registro = registros.ultimo();
        assertEquals(ControladorReservaPresencial.RESERVA_RECHAZADA, registro.tipoAccion());
        assertEquals(RegistroAuditoria.RECHAZADO, registro.resultado());
        assertEquals(2L, registro.idEjecutor());
        assertEquals("3 inasistencias", registro.justificacion());
        assertMensaje(ControladorReservaPresencial.SIN_CLIENTE,
                () -> controlador.seleccionarServicio(1L));
    }

    @Test
    void lasInasistenciasSeVuelvenAContarAlIniciarLaReserva() {
        FichaCliente ficha = controlador.buscarCliente("600000003").orElseThrow();
        faltas.put(3L, 3);

        assertThrows(ClienteBloqueadoException.class,
                () -> controlador.iniciarReserva(ficha, Canal.PRESENCIAL));
    }

    @Test
    void siFaltaMientrasTantoLaCadenaLoBloqueaAlConfirmar() {
        faltas.put(3L, 2);
        controlador.iniciarReserva(controlador.buscarCliente("600000003").orElseThrow(),
                Canal.PRESENCIAL);
        controlador.seleccionarServicio(1L);
        controlador.seleccionarHora(controlador.seleccionarDia(HOY.plusDays(1), 2L).getFirst());
        faltas.put(3L, 3);

        assertThrows(ClienteBloqueadoException.class, controlador::confirmar);
        assertTrue(citas.isEmpty());
        assertTrue(eventos.isEmpty());
    }

    @Test
    void unaCuentaInactivaTampocoPuedeReservar() {
        Cliente bloqueado = new Cliente(4L, "Luis", "Inactivo", "600000004", null, false, null,
                EstadoCuenta.INACTIVA, HOY, Canal.PRESENCIAL, false);

        assertThrows(ClienteBloqueadoException.class,
                () -> controlador.iniciarReserva(new FichaCliente(bloqueado, 0), Canal.PRESENCIAL));
    }

    @Test
    void conDosInasistenciasSeReservaYSeAvisaALosObservadores() {
        faltas.put(3L, 2);
        FichaCliente ficha = controlador.buscarCliente("600000003").orElseThrow();

        controlador.iniciarReserva(ficha, Canal.TELEFONICA);
        controlador.seleccionarServicio(1L);
        List<FranjaHoraria> huecos = controlador.seleccionarDia(HOY.plusDays(1), 2L);
        controlador.seleccionarHora(huecos.getFirst());
        assertEquals(Dinero.euros("15.00"), controlador.calcularPrecio());
        Cita cita = controlador.confirmar();

        assertEquals(1, citas.size());
        assertEquals(EstadoPendiente.getInstancia(), cita.getEstado());
        assertEquals(Canal.TELEFONICA, cita.getCanal());
        assertSame(carlos, cita.getCliente());
        assertSame(eva, cita.getRegistradaPor());

        assertEquals(1, eventos.size());
        EventoCita evento = eventos.getFirst();
        assertEquals(TipoEvento.CREADA, evento.tipo());
        assertEquals(cita.getId(), evento.idCita());
        assertTrue(evento.porLocal());
        assertMensaje(ControladorReservaPresencial.SIN_CLIENTE, controlador::calcularPrecio);
    }

    @Test
    void unClienteNuevoPuedeReservarJustoDespuesDelAlta() {
        FichaCliente ficha = controlador.darDeAlta("José", "Martínez", "622333444",
                Canal.PRESENCIAL, true);

        controlador.iniciarReserva(ficha, Canal.PRESENCIAL);
        controlador.seleccionarServicio(1L);
        controlador.seleccionarHora(controlador.seleccionarDia(HOY, 2L).getFirst());
        Cita cita = controlador.confirmar();

        assertEquals(100L, cita.getCliente().getId());
        assertEquals(Canal.PRESENCIAL, cita.getCanal());
    }

    @Test
    void siElClienteCambiaDeIdeaNoSeGuardaNingunaCita() {
        controlador.iniciarReserva(controlador.buscarCliente("600000003").orElseThrow(),
                Canal.PRESENCIAL);
        controlador.seleccionarServicio(1L);

        controlador.cancelar();

        assertMensaje(ControladorReservaPresencial.SIN_CLIENTE, controlador::confirmar);
        assertTrue(citas.isEmpty());
        assertTrue(eventos.isEmpty());
    }

    @Test
    void soloValenLosCanalesDelLocal() {
        FichaCliente ficha = controlador.buscarCliente("600000003").orElseThrow();

        assertMensaje(ControladorReservaPresencial.CANAL_NO_VALIDO,
                () -> controlador.iniciarReserva(ficha, Canal.TELEGRAM));
        assertMensaje(ControladorReservaPresencial.CANAL_NO_VALIDO,
                () -> controlador.darDeAlta("José", "Martínez", "622333444", Canal.ESCRITORIO,
                        true));
    }

    private static void assertMensaje(String esperado, Runnable accion) {
        ReglaNegocioException error = assertThrows(ReglaNegocioException.class, accion::run);
        assertEquals(esperado, error.getMessage());
    }

    /** Usuarios en memoria. Los nuevos reciben ids desde el 100. */
    private static final class UsuariosFalsos extends UsuarioDAO {

        private final Map<Long, Usuario> porId = new HashMap<>();
        private final List<Usuario> guardados = new ArrayList<>();
        private long siguienteId = 100;

        void anadir(Usuario usuario) {
            porId.put(usuario.getId(), usuario);
        }

        @Override
        public Optional<Usuario> buscarPorTelefono(String telefono) {
            return porId.values().stream().filter(u -> telefono.equals(u.getTelefono()))
                    .findFirst();
        }

        @Override
        public void guardar(Usuario usuario) {
            if (usuario.getId() == null) {
                usuario.asignarId(siguienteId++);
            }
            porId.put(usuario.getId(), usuario);
            guardados.add(usuario);
        }
    }

    /** Consentimientos en memoria, por id de usuario. */
    private static final class ConsentimientosFalsos extends ConsentimientoDAO {

        private final Map<Long, ConsentimientoRGPD> aceptados = new HashMap<>();

        @Override
        public void guardar(long idUsuario, ConsentimientoRGPD consentimiento) {
            aceptados.put(idUsuario, consentimiento);
        }
    }
}
