package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ControladorReservasModificacionTest {

    private static final ZoneId ZONA = ZoneId.of("Europe/Madrid");

    private static final Cliente CLIENTE = new Cliente(
            3L, "Carlos", "Cliente", "600000003", "cliente@noghost.local",
            true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.ESCRITORIO, false);
    private static final Empleado EVA = new Empleado(
            2L, "Eva", "Empleada", "600000002", "eva@noghost.local",
            true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1));
    private static final Empleado LUIS = new Empleado(
            4L, "Luis", "Estilista", "600000004", "luis@noghost.local",
            true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1));
    private static final Servicio CORTE = new Servicio(
            1L, "Corte de pelo", 30, new BigDecimal("15.00"), true);

    private static Cita crearCitaPendiente(long id, Empleado profesional, LocalDateTime inicio) {
        FranjaHoraria franja = new FranjaHoraria(inicio, inicio.plusMinutes(CORTE.duracionMin()));
        return new Cita(
                id, "NG-2027-000000" + id, CLIENTE, CORTE, profesional, franja,
                Canal.ESCRITORIO, Dinero.euros("15.00"), null, null,
                LocalDateTime.of(2027, 1, 1, 9, 0),
                EstadoPendiente.getInstancia(), false, false);
    }

    private static FuenteDisponibilidad fuenteEnMemoria(Map<Long, Cita> almacen, int aforo) {
        return new FuenteDisponibilidad() {
            @Override
            public int obtenerAforo() {
                return aforo;
            }

            @Override
            public List<Turno> turnosDe(long idEmpleado, DayOfWeek diaSemana) {
                return List.of(new Turno(diaSemana, LocalTime.of(9, 0), LocalTime.of(14, 0)));
            }

            @Override
            public List<Ausencia> ausenciasDe(long idEmpleado, LocalDate fecha) {
                return List.of();
            }

            @Override
            public List<Cita> citasActivasDelDia(LocalDate fecha) {
                return almacen.values().stream()
                        .filter(Cita::ocupaHueco)
                        .filter(c -> c.getFranja().fecha().equals(fecha))
                        .toList();
            }
        };
    }

    @Test
    void modificarCitaATiempoLiberaHuecoAntiguoYPublicaEvento() {
        Clock reloj = Clock.fixed(
                LocalDateTime.of(2027, 1, 5, 9, 0).atZone(ZONA).toInstant(), ZONA);
        LocalDate dia = LocalDate.of(2027, 1, 7);
        Cita cita = crearCitaPendiente(10L, EVA, LocalDateTime.of(dia, LocalTime.of(10, 0)));
        Map<Long, Cita> almacen = new HashMap<>();
        almacen.put(cita.getId(), cita);

        GestorDisponibilidad disponibilidad = new GestorDisponibilidad(fuenteEnMemoria(almacen, 1));
        ValidadorTurno cadena = new ValidadorTurno(disponibilidad);
        cadena.enlazar(new ValidadorAforo(disponibilidad));
        PublicadorEventos publicador = new PublicadorEventos();
        List<EventoCita> eventos = new ArrayList<>();
        publicador.suscribir(eventos::add);

        ControladorReservas controlador = new ControladorReservas(
                disponibilidad,
                cadena,
                () -> List.of(CORTE),
                () -> List.of(EVA, LUIS),
                (c, a) -> true,
                (c, a) -> {
                    almacen.put(c.getId(), c);
                    return true;
                },
                id -> Optional.ofNullable(almacen.get(id)),
                cl -> List.copyOf(almacen.values()),
                publicador,
                reloj);

        FranjaHoraria nuevaFranja = new FranjaHoraria(
                LocalDateTime.of(dia, LocalTime.of(11, 0)),
                LocalDateTime.of(dia, LocalTime.of(11, 30)));

        Cita modificada = controlador.modificarCita(10L, LUIS.getId(), nuevaFranja);

        assertSame(LUIS, modificada.getProfesional());
        assertEquals(nuevaFranja, modificada.getFranja());
        assertEquals(Dinero.euros("15.00"), modificada.getPrecioAplicado());
        assertEquals(CORTE, modificada.getServicio());
        assertTrue(disponibilidad.profesionalLibre(
                EVA, new FranjaHoraria(LocalDateTime.of(dia, LocalTime.of(10, 0)),
                        LocalDateTime.of(dia, LocalTime.of(10, 30)))));
        assertFalse(disponibilidad.profesionalLibre(LUIS, nuevaFranja));
        assertEquals(1, eventos.size());
        assertEquals(TipoEvento.MODIFICADA, eventos.getFirst().tipo());
    }

    @Test
    void rechazaModificacionConMenosDe24Horas() {
        Clock reloj = Clock.fixed(
                LocalDateTime.of(2027, 1, 6, 11, 0).atZone(ZONA).toInstant(), ZONA);
        LocalDate dia = LocalDate.of(2027, 1, 7);
        Cita cita = crearCitaPendiente(10L, EVA, LocalDateTime.of(dia, LocalTime.of(10, 0))); // 23 h
        Map<Long, Cita> almacen = Map.of(10L, cita);

        GestorDisponibilidad disponibilidad = new GestorDisponibilidad(fuenteEnMemoria(almacen, 2));
        ControladorReservas controlador = new ControladorReservas(
                disponibilidad,
                new ValidadorTurno(disponibilidad),
                () -> List.of(CORTE),
                () -> List.of(EVA, LUIS),
                (c, a) -> true,
                (c, a) -> true,
                id -> Optional.ofNullable(almacen.get(id)),
                cl -> List.of(cita),
                new PublicadorEventos(),
                reloj);

        FranjaHoraria nuevaFranja = new FranjaHoraria(
                LocalDateTime.of(dia, LocalTime.of(12, 0)),
                LocalDateTime.of(dia, LocalTime.of(12, 30)));

        assertThrows(ReglaNegocioException.class,
                () -> controlador.modificarCita(10L, EVA.getId(), nuevaFranja));
        assertThrows(ReglaNegocioException.class,
                () -> controlador.huecosParaModificar(10L, dia, EVA.getId()));
    }

    @Test
    void rechazaModificarCitaCanceladaOHuecoRecienOcupado() {
        Clock reloj = Clock.fixed(
                LocalDateTime.of(2027, 1, 5, 9, 0).atZone(ZONA).toInstant(), ZONA);
        LocalDate dia = LocalDate.of(2027, 1, 7);
        Cita cancelada = crearCitaPendiente(11L, EVA, LocalDateTime.of(dia, LocalTime.of(10, 0)));
        cancelada.cancelar();
        assertSame(EstadoCancelada.getInstancia(), cancelada.getEstado());

        Cita pendiente = crearCitaPendiente(12L, EVA, LocalDateTime.of(dia, LocalTime.of(10, 0)));
        Map<Long, Cita> almacen = Map.of(11L, cancelada, 12L, pendiente);

        GestorDisponibilidad disponibilidad = new GestorDisponibilidad(fuenteEnMemoria(almacen, 2));
        ControladorReservas controlador = new ControladorReservas(
                disponibilidad,
                new ValidadorTurno(disponibilidad),
                () -> List.of(CORTE),
                () -> List.of(EVA, LUIS),
                (c, a) -> true,
                (c, a) -> false, // simula concurrencia: otro ocupó el hueco
                id -> Optional.ofNullable(almacen.get(id)),
                cl -> List.of(cancelada, pendiente),
                new PublicadorEventos(),
                reloj);

        FranjaHoraria nuevaFranja = new FranjaHoraria(
                LocalDateTime.of(dia, LocalTime.of(11, 0)),
                LocalDateTime.of(dia, LocalTime.of(11, 30)));

        assertThrows(ReglaNegocioException.class,
                () -> controlador.modificarCita(11L, EVA.getId(), nuevaFranja));
        assertThrows(ReglaNegocioException.class,
                () -> controlador.modificarCita(12L, EVA.getId(), nuevaFranja));
    }
}
