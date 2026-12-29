package es.unileon.noghost.bot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.antighosting.Penalizacion;
import es.unileon.noghost.antighosting.PoliticaAntiGhosting;
import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.control.ControladorCitasImpl;
import es.unileon.noghost.control.ControladorReservas;
import es.unileon.noghost.control.ControladorTelegram;
import es.unileon.noghost.negocio.Ausencia;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.negocio.Turno;
import es.unileon.noghost.pagos.ServicioCobrosFalso;
import es.unileon.noghost.persistencia.AuditoriaDAO;
import es.unileon.noghost.persistencia.TelegramVinculacionDAO;
import es.unileon.noghost.persistencia.UsuarioDAO;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.reservas.EstadoCancelada;
import es.unileon.noghost.reservas.EstadoPendiente;
import es.unileon.noghost.reservas.EventoCita;
import es.unileon.noghost.reservas.FuenteDisponibilidad;
import es.unileon.noghost.reservas.GestorDisponibilidad;
import es.unileon.noghost.reservas.PublicadorEventos;
import es.unileon.noghost.reservas.TipoEvento;
import es.unileon.noghost.reservas.ValidadorAforo;
import es.unileon.noghost.reservas.ValidadorTurno;
import es.unileon.noghost.usuarios.Cliente;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Demuestra que {@code /reservar} (RF-07) y {@code /cancelar} (RF-04) por Telegram reutilizan los
 * mismos controladores y patrones ({@link ControladorReservas} y {@link ControladorCitasImpl}) que
 * la aplicación de escritorio.
 */
class FlujoReservasBotTest {

    private static final ZoneId ZONA = ZoneId.of("Europe/Madrid");
    // Domingo 03/01/2027 a las 10:00 en Madrid (09:00Z).
    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2027-01-03T09:00:00Z"), ZONA);

    private Cliente carlos;
    private Empleado eva;
    private Servicio corte;
    private Map<Long, Cita> citas;
    private Map<Long, Penalizacion> penalizaciones;
    private List<EventoCita> eventos;
    private DespachadorBot despachador;

    @BeforeEach
    void preparar() {
        carlos = new Cliente(3L, "Carlos", "Cliente", "600000003", "cliente@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.TELEGRAM, false);
        eva = new Empleado(2L, "Eva", "Empleada", "600000002", "empleado@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1));
        corte = new Servicio(1L, "Corte de pelo", 30, new BigDecimal("20.00"), true);
        citas = new LinkedHashMap<>();
        penalizaciones = new LinkedHashMap<>();
        eventos = new ArrayList<>();

        PublicadorEventos publicador = new PublicadorEventos();
        publicador.suscribir(eventos::add);

        FuenteDisponibilidad fuente = new FuenteDisponibilidad() {
            @Override
            public List<Turno> turnosDe(long idEmpleado, DayOfWeek dia) {
                return idEmpleado == 2L
                        ? List.of(new Turno(dia, LocalTime.of(9, 0), LocalTime.of(13, 0)))
                        : List.of();
            }

            @Override
            public List<Ausencia> ausenciasDe(long idEmpleado, LocalDate fecha) {
                return List.of();
            }

            @Override
            public List<Cita> citasActivasDelDia(LocalDate fecha) {
                return citas.values().stream()
                        .filter(Cita::ocupaHueco)
                        .filter(c -> c.getFranja().fecha().equals(fecha))
                        .toList();
            }

            @Override
            public int obtenerAforo() {
                return 2;
            }
        };

        GestorDisponibilidad disponibilidad = new GestorDisponibilidad(fuente, 30);
        Supplier<ControladorReservas> fabricaReservas = () -> {
            ValidadorTurno cadena = new ValidadorTurno(disponibilidad);
            cadena.enlazar(new ValidadorAforo(disponibilidad));
            return new ControladorReservas(
                    disponibilidad,
                    cadena,
                    () -> List.of(corte),
                    () -> List.of(eva),
                    (cita, aforo) -> {
                        long id = citas.size() + 1L;
                        cita.asignarId(id);
                        citas.put(id, cita);
                        return true;
                    },
                    cl -> citas.values().stream()
                            .filter(c -> c.getCliente().getId().equals(cl.getId()))
                            .toList(),
                    publicador,
                    RELOJ);
        };

        ControladorCitasImpl controladorCitas = new ControladorCitasImpl(
                id -> Optional.ofNullable(citas.get(id)),
                idCliente -> citas.values().stream()
                        .filter(c -> c.getCliente().getId().equals(idCliente))
                        .toList(),
                cita -> citas.put(cita.getId(), cita),
                idCita -> Optional.ofNullable(penalizaciones.get(idCita)),
                p -> {
                    if (p.getId() == 0) {
                        p.asignarId(penalizaciones.size() + 1L);
                    }
                    penalizaciones.put(p.getIdCita(), p);
                },
                p -> penalizaciones.put(p.getIdCita(), p),
                new PoliticaAntiGhosting(RELOJ),
                new ServicioCobrosFalso(RELOJ),
                publicador,
                new ControladorCitasImpl.EjecutorTransaccion() {
                    @Override
                    public <T> T ejecutar(Supplier<T> operacion) {
                        return operacion.get();
                    }
                });

        UsuarioDAO usuarioDAO = new UsuarioDAO() {
            @Override
            public Optional<Usuario> buscarPorId(long id) {
                return id == 3L ? Optional.of(carlos) : Optional.empty();
            }
        };
        TelegramVinculacionDAO vinculacionDAO = new TelegramVinculacionDAO() {
            @Override
            public Optional<Long> buscarIdClientePorChat(String chatId) {
                return "chat-carlos".equals(chatId) ? Optional.of(3L) : Optional.empty();
            }
        };
        AuditoriaDAO auditoriaNoOp = new AuditoriaDAO() {
            @Override
            public long insertar(RegistroAuditoria r) {
                return 1L;
            }
        };
        ControladorTelegram controladorTelegram = new ControladorTelegram(
                usuarioDAO,
                vinculacionDAO,
                new ServicioAuditoria(auditoriaNoOp, SesionUsuario.getInstancia(), RELOJ) { },
                RELOJ);

        GestorConversacionBot conversacion = new GestorConversacionBot(
                controladorTelegram, fabricaReservas, controladorCitas, RELOJ);

        despachador = new DespachadorBot()
                .registrar("/reservar", conversacion::iniciarReserva)
                .registrar("/citas", conversacion::listarMisCitas)
                .registrar("/cancelar", conversacion::iniciarCancelacion)
                .registrarManejadorTextoLibre(conversacion::continuarConversacion);
    }

    @Test
    void reservaYCancelacionPorChatUsanLosControladoresDeCore() {
        String paso1 = despachador.despachar("chat-carlos", "/reservar");
        assertTrue(paso1.contains("Corte de pelo"));

        String paso2 = despachador.despachar("chat-carlos", "1");
        assertTrue(paso2.contains("Eva Empleada"));

        String paso3 = despachador.despachar("chat-carlos", "1");
        assertTrue(paso3.contains("dd/MM/yyyy"));

        String paso4 = despachador.despachar("chat-carlos", "05/01/2027");
        assertTrue(paso4.contains("09:00"));

        String paso5 = despachador.despachar("chat-carlos", "1");
        assertTrue(paso5.contains("20,00 €"));

        String confirmada = despachador.despachar("chat-carlos", "SI");
        assertTrue(confirmada.contains("Reserva confirmada"));
        assertEquals(1, citas.size());
        Cita creada = citas.values().iterator().next();
        assertEquals(Canal.TELEGRAM, creada.getCanal());
        assertSame(EstadoPendiente.getInstancia(), creada.getEstado());
        assertEquals(TipoEvento.CREADA, eventos.getFirst().tipo());

        String listado = despachador.despachar("chat-carlos", "/citas");
        assertTrue(listado.contains(creada.getCodigo()));

        String elegirCancelar = despachador.despachar("chat-carlos", "/cancelar");
        assertTrue(elegirCancelar.contains(creada.getCodigo()));

        String resumenCancelar = despachador.despachar("chat-carlos", "1");
        assertTrue(resumenCancelar.contains("0 €"));

        String cancelada = despachador.despachar("chat-carlos", "SI");
        assertTrue(cancelada.contains("cancelada sin coste"));
        assertSame(EstadoCancelada.getInstancia(), creada.getEstado());
        assertEquals(TipoEvento.CANCELADA, eventos.getLast().tipo());
    }

    @Test
    void chatSinVincularDebeHacerLoginAntesDeReservarOCancelar() {
        String respuestaReservar = despachador.despachar("chat-desconocido", "/reservar");
        String respuestaCancelar = despachador.despachar("chat-desconocido", "/cancelar");

        assertTrue(respuestaReservar.contains("/login"));
        assertTrue(respuestaCancelar.contains("/login"));
        assertTrue(citas.isEmpty());
    }
}
