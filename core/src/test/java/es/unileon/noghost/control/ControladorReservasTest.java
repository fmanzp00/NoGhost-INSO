package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import es.unileon.noghost.reservas.Cita;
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
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ControladorReservasTest {

    private static final ZoneId ZONA = ZoneId.of("Europe/Madrid");
    // Sábado 26/12/2026 a las 11:00 hora local Madrid (10:00Z).
    private static final Clock RELOJ_FIJO =
            Clock.fixed(Instant.parse("2026-12-26T10:00:00Z"), ZONA);
    private static final LocalDate LUNES_FUTURO = LocalDate.of(2026, 12, 28);

    private Cliente carlos;
    private Empleado eva;
    private Servicio corte;
    private List<Cita> almacenCitas;
    private List<EventoCita> eventosPublicados;
    private boolean simularConflictoUltimoMomento;
    private ControladorReservas controlador;

    @BeforeEach
    void preparar() {
        carlos = new Cliente(3L, "Carlos", "Cliente", "600000003", "cliente@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.ESCRITORIO, false);
        eva = new Empleado(2L, "Eva", "Empleada", "600000002", "empleado@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1));
        corte = new Servicio(1L, "Corte de pelo", 30, new BigDecimal("15.00"), true);
        almacenCitas = new ArrayList<>();
        eventosPublicados = new ArrayList<>();
        simularConflictoUltimoMomento = false;

        FuenteDisponibilidad fuente = new FuenteDisponibilidad() {
            @Override
            public List<Turno> turnosDe(long idEmpleado, DayOfWeek diaSemana) {
                if (idEmpleado == eva.getId()
                        && (diaSemana == DayOfWeek.MONDAY || diaSemana == DayOfWeek.SATURDAY)) {
                    return List.of(new Turno(diaSemana, LocalTime.of(9, 0), LocalTime.of(13, 0)));
                }
                return List.of();
            }

            @Override
            public List<Ausencia> ausenciasDe(long idEmpleado, LocalDate fecha) {
                return List.of();
            }

            @Override
            public List<Cita> citasActivasDelDia(LocalDate fecha) {
                return almacenCitas.stream()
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
        ValidadorTurno cadena = new ValidadorTurno(disponibilidad);
        cadena.enlazar(new ValidadorAforo(disponibilidad));

        PublicadorEventos publicador = new PublicadorEventos();
        publicador.suscribir(eventosPublicados::add);

        controlador = new ControladorReservas(
                disponibilidad,
                cadena,
                () -> List.of(corte),
                () -> List.of(eva),
                (cita, aforo) -> {
                    if (simularConflictoUltimoMomento) {
                        return false;
                    }
                    cita.asignarId(almacenCitas.size() + 1L);
                    almacenCitas.add(cita);
                    return true;
                },
                cl -> almacenCitas.stream()
                        .filter(c -> c.getCliente().getId().equals(cl.getId()))
                        .toList(),
                publicador,
                RELOJ_FIJO);
    }

    @Test
    void completaFlujoDeReservaYApareceEnMisCitas() {
        controlador.iniciarReserva(carlos, Canal.ESCRITORIO);
        controlador.seleccionarServicio(corte.id());
        List<FranjaHoraria> huecos = controlador.seleccionarDia(LUNES_FUTURO, eva.getId());
        assertFalse(huecos.isEmpty());

        controlador.seleccionarHora(huecos.getFirst());
        assertEquals(Dinero.euros("15.00"), controlador.calcularPrecioActual());

        Cita creada = controlador.confirmarReserva();

        assertEquals(1L, creada.getId());
        assertEquals(EstadoPendiente.getInstancia(), creada.getEstado());
        assertTrue(controlador.getReservaEnCurso().isEmpty());
        assertEquals(1, controlador.verMisCitas(carlos).size());
    }

    @Test
    void filtraTramosYaPasadosEnElDiaActualYRechazaFechasPasadas() {
        controlador.iniciarReserva(carlos, Canal.ESCRITORIO);
        controlador.seleccionarServicio(corte.id());

        assertThrows(ReglaNegocioException.class,
                () -> controlador.seleccionarDia(LocalDate.of(2026, 12, 25), eva.getId()));

        // Hoy es sábado 26/12 a las 11:00: del turno 09:00-13:00 solo quedan desde las 11:00.
        List<FranjaHoraria> huecosHoy = controlador.seleccionarDia(LocalDate.of(2026, 12, 26), eva.getId());
        assertEquals(4, huecosHoy.size());
        assertEquals(LocalTime.of(11, 0), huecosHoy.getFirst().horaInicio());
    }

    @Test
    void informaConReglaDeNegocioSiElHuecoSeOcupaJustoAntesDeConfirmar() {
        controlador.iniciarReserva(carlos, Canal.ESCRITORIO);
        controlador.seleccionarServicio(corte.id());
        List<FranjaHoraria> huecos = controlador.seleccionarDia(LUNES_FUTURO, eva.getId());
        controlador.seleccionarHora(huecos.getFirst());

        simularConflictoUltimoMomento = true;
        assertThrows(ReglaNegocioException.class, controlador::confirmarReserva);
        assertTrue(almacenCitas.isEmpty());
        assertTrue(eventosPublicados.isEmpty());
    }

    @Test
    void publicaEventoCreadaYDetectaAvisoDeMenosDe24Horas() {
        controlador.iniciarReserva(carlos, Canal.ESCRITORIO);
        controlador.seleccionarServicio(corte.id());

        List<FranjaHoraria> huecosHoy = controlador.seleccionarDia(LocalDate.of(2026, 12, 26), eva.getId());
        assertTrue(controlador.faltaMenosDe24Horas(huecosHoy.getFirst()));

        List<FranjaHoraria> huecosLunes = controlador.seleccionarDia(LUNES_FUTURO, eva.getId());
        assertFalse(controlador.faltaMenosDe24Horas(huecosLunes.getFirst()));

        controlador.seleccionarHora(huecosLunes.getFirst());
        Cita creada = controlador.confirmarReserva();

        assertEquals(1, eventosPublicados.size());
        EventoCita evento = eventosPublicados.getFirst();
        assertEquals(TipoEvento.CREADA, evento.tipo());
        assertEquals(creada.getId(), evento.idCita());
        assertEquals(carlos, evento.destinatario());
        assertFalse(evento.porLocal());
    }
}
