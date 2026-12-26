package es.unileon.noghost.reservas;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.negocio.Ausencia;
import es.unileon.noghost.negocio.Pausa;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.negocio.Turno;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ValidadorReservaTest {

    private static final LocalDate LUNES = LocalDate.of(2026, 12, 28);

    private Cliente cliente;
    private Empleado eva;
    private Empleado ana;
    private Servicio corte30;
    private FuenteDisponibilidadMemoria fuente;
    private GestorDisponibilidad disponibilidad;

    @BeforeEach
    void prepararEscenario() {
        cliente = new Cliente(3L, "Carlos", "Cliente", "600000003", "cliente@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.ESCRITORIO, false);
        ana = new Empleado(1L, "Ana", "Admin", "600000001", "admin@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1));
        eva = new Empleado(2L, "Eva", "Empleada", "600000002", "empleado@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1));
        corte30 = new Servicio(1L, "Corte de pelo", 30, new BigDecimal("15.00"), true);

        fuente = new FuenteDisponibilidadMemoria(2);
        Turno turnoConPausa = new Turno(
                DayOfWeek.MONDAY,
                LocalTime.of(9, 0),
                LocalTime.of(15, 0),
                List.of(new Pausa(LocalTime.of(12, 0), LocalTime.of(12, 30))));
        fuente.anadirTurno(eva.getId(), turnoConPausa);
        fuente.anadirTurno(ana.getId(), turnoConPausa);
        disponibilidad = new GestorDisponibilidad(fuente, 30);
    }

    @Test
    void laCadenaRechazaUnaFranjaFueraDeTurnoEnPausaOEnAusencia() {
        ValidadorReserva cadena = montarCadenaBase();

        ReservaBuilder fueraDeHorario = reservaPara(eva, LocalTime.of(15, 0), LocalTime.of(15, 30));
        assertThrows(ReglaNegocioException.class, () -> cadena.validar(fueraDeHorario));

        ReservaBuilder enPausa = reservaPara(eva, LocalTime.of(12, 0), LocalTime.of(12, 30));
        assertThrows(ReglaNegocioException.class, () -> cadena.validar(enPausa));

        ReservaBuilder valida = reservaPara(eva, LocalTime.of(10, 0), LocalTime.of(10, 30));
        assertDoesNotThrow(() -> cadena.validar(valida));

        fuente.anadirAusencia(eva.getId(), new Ausencia(LUNES, LUNES, "Vacaciones"));
        assertThrows(ReglaNegocioException.class, () -> cadena.validar(valida));
    }

    @Test
    void laCadenaRechazaUnAforoLlenoOProfesionalYaOcupado() {
        fuente.setAforo(1);
        ValidadorReserva cadena = montarCadenaBase();

        Cita citaAna = reservaPara(ana, LocalTime.of(10, 0), LocalTime.of(10, 30)).construir();
        fuente.anadirCita(citaAna);

        // Eva está libre, pero el local solo tiene aforo = 1 puesto y Ana lo ocupa a las 10:00.
        ReservaBuilder evaMismaHora = reservaPara(eva, LocalTime.of(10, 0), LocalTime.of(10, 30));
        assertThrows(ReglaNegocioException.class, () -> cadena.validar(evaMismaHora));

        // Con aforo = 2 puestos, Eva sí cabe a las 10:00, pero Ana no puede doblarse consigo misma.
        fuente.setAforo(2);
        assertDoesNotThrow(() -> cadena.validar(evaMismaHora));
        ReservaBuilder anaDoble = reservaPara(ana, LocalTime.of(10, 0), LocalTime.of(10, 30));
        assertThrows(ReglaNegocioException.class, () -> cadena.validar(anaDoble));
    }

    @Test
    void nuevoValidadorNoCambiaLosDemas() {
        AtomicBoolean ejecutado = new AtomicBoolean(false);
        ValidadorReserva nuevoEslabon = new ValidadorReserva() {
            @Override
            protected void comprobar(ReservaBuilder reserva) {
                ejecutado.set(true);
                if ("Bloqueado".equals(reserva.getCliente().getNombre())) {
                    throw new ReglaNegocioException("Cliente bloqueado.");
                }
            }
        };

        ValidadorTurno primero = new ValidadorTurno(disponibilidad);
        primero.enlazar(new ValidadorAforo(disponibilidad)).enlazar(nuevoEslabon);

        ReservaBuilder valida = reservaPara(eva, LocalTime.of(10, 0), LocalTime.of(10, 30));
        assertDoesNotThrow(() -> primero.validar(valida));
        assertTrue(ejecutado.get());

        Cliente bloqueado = new Cliente(99L, "Bloqueado", "Test", "699000000", null,
                false, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.ESCRITORIO, false);
        ReservaBuilder deBloqueado = new ReservaBuilder(bloqueado, Canal.ESCRITORIO)
                .conServicio(corte30)
                .conProfesional(eva)
                .enFranja(FranjaHoraria.de(LUNES, LocalTime.of(10, 0), LocalTime.of(10, 30)));
        assertThrows(ReglaNegocioException.class, () -> primero.validar(deBloqueado));
    }

    @Test
    void huecosLibresExcluyePausasYCitasOcupadasPeroPermiteCitasContiguasEnOtroTramo() {
        fuente.anadirCita(reservaPara(eva, LocalTime.of(9, 30), LocalTime.of(10, 0)).construir());

        List<FranjaHoraria> huecos = disponibilidad.huecosLibres(corte30, LUNES, eva);

        // Turno 9:00-15:00 en tramos de 30 min = 12 tramos, menos pausa 12:00-12:30 y cita 9:30-10:00 = 10 huecos.
        assertEquals(10, huecos.size());
        assertTrue(huecos.contains(FranjaHoraria.de(LUNES, LocalTime.of(9, 0), LocalTime.of(9, 30))));
        assertFalse(huecos.contains(FranjaHoraria.de(LUNES, LocalTime.of(9, 30), LocalTime.of(10, 0))));
        assertFalse(huecos.contains(FranjaHoraria.de(LUNES, LocalTime.of(12, 0), LocalTime.of(12, 30))));
    }

    private ValidadorReserva montarCadenaBase() {
        ValidadorTurno turno = new ValidadorTurno(disponibilidad);
        turno.enlazar(new ValidadorAforo(disponibilidad));
        return turno;
    }

    private ReservaBuilder reservaPara(Empleado profesional, LocalTime inicio, LocalTime fin) {
        return new ReservaBuilder(cliente, Canal.ESCRITORIO)
                .conServicio(corte30)
                .conProfesional(profesional)
                .enFranja(FranjaHoraria.de(LUNES, inicio, fin));
    }

    private static final class FuenteDisponibilidadMemoria implements FuenteDisponibilidad {

        private int aforo;
        private final Map<Long, List<Turno>> turnos = new HashMap<>();
        private final Map<Long, List<Ausencia>> ausencias = new HashMap<>();
        private final List<Cita> citas = new ArrayList<>();

        FuenteDisponibilidadMemoria(int aforo) {
            this.aforo = aforo;
        }

        void setAforo(int aforo) {
            this.aforo = aforo;
        }

        void anadirTurno(long idEmpleado, Turno turno) {
            turnos.computeIfAbsent(idEmpleado, k -> new ArrayList<>()).add(turno);
        }

        void anadirAusencia(long idEmpleado, Ausencia ausencia) {
            ausencias.computeIfAbsent(idEmpleado, k -> new ArrayList<>()).add(ausencia);
        }

        void anadirCita(Cita cita) {
            citas.add(cita);
        }

        @Override
        public List<Turno> turnosDe(long idEmpleado, DayOfWeek diaSemana) {
            return turnos.getOrDefault(idEmpleado, List.of()).stream()
                    .filter(t -> t.diaSemana() == diaSemana)
                    .toList();
        }

        @Override
        public List<Ausencia> ausenciasDe(long idEmpleado, LocalDate fecha) {
            return ausencias.getOrDefault(idEmpleado, List.of());
        }

        @Override
        public List<Cita> citasActivasDelDia(LocalDate fecha) {
            return citas.stream()
                    .filter(Cita::ocupaHueco)
                    .filter(c -> c.getFranja().fecha().equals(fecha))
                    .toList();
        }

        @Override
        public int obtenerAforo() {
            return aforo;
        }
    }
}
