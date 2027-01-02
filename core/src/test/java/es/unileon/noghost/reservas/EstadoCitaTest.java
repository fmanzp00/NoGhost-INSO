package es.unileon.noghost.reservas;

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
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class EstadoCitaTest {

    private static Cita nuevaCitaPendiente() {
        Cliente cliente = new Cliente(3L, "Carlos", "Cliente", "600000003", "cliente@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.ESCRITORIO, false);
        Empleado empleado = new Empleado(2L, "Eva", "Empleada", "600000002", "empleado@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1));
        Servicio servicio = new Servicio(1L, "Corte de pelo", 30, new BigDecimal("15.00"), true);
        FranjaHoraria franja = new FranjaHoraria(
                LocalDateTime.of(2026, 12, 30, 10, 0),
                LocalDateTime.of(2026, 12, 30, 10, 30));
        return new Cita(
                10L, "NG-2026-00000010", cliente, servicio, empleado, franja,
                Canal.ESCRITORIO, Dinero.euros("15.00"), null, null,
                LocalDateTime.of(2026, 12, 28, 9, 0),
                EstadoPendiente.getInstancia(), false, false);
    }

    @Test
    void citaPendientePermiteTransicionesValidasYRechazaRepeticiones() {
        Cita cita = nuevaCitaPendiente();
        assertTrue(cita.permiteCancelar());

        cita.cancelar();

        assertSame(EstadoCancelada.getInstancia(), cita.getEstado());
        assertFalse(cita.permiteCancelar());
        assertFalse(cita.ocupaHueco());
        assertThrows(ReglaNegocioException.class, cita::cancelar);
        assertThrows(ReglaNegocioException.class, cita::marcarNoAsistido);
        assertThrows(ReglaNegocioException.class, cita::completar);
    }

    @Test
    void cobrarCitaCanceladaLanzaExcepcion() {
        Cita cita = nuevaCitaPendiente();
        cita.cancelar();

        ReglaNegocioException error = assertThrows(ReglaNegocioException.class, cita::cobrar);

        assertEquals("No se puede cobrar una cita en estado «Cancelada».", error.getMessage());
    }

    @Test
    void cancelarYNoAsistidoPermitenPerdonarHaciaCanceladaSinCargo() {
        Cita cancelada = nuevaCitaPendiente();
        cancelada.cancelar();
        cancelada.perdonar();
        assertSame(EstadoCanceladaSinCargo.getInstancia(), cancelada.getEstado());
        assertThrows(ReglaNegocioException.class, cancelada::perdonar);
        assertThrows(ReglaNegocioException.class, cancelada::cobrar);

        Cita noAsistida = nuevaCitaPendiente();
        noAsistida.marcarNoAsistido();
        assertSame(EstadoNoAsistido.getInstancia(), noAsistida.getEstado());
        assertThrows(ReglaNegocioException.class, noAsistida::cobrar);
        noAsistida.perdonar();
        assertSame(EstadoCanceladaSinCargo.getInstancia(), noAsistida.getEstado());
    }

    @Test
    void completarYCobrarCitaPendienteYCompletadaFunciona() {
        Cita cita = nuevaCitaPendiente();
        cita.cobrar();
        assertSame(EstadoCompletada.getInstancia(), cita.getEstado());

        cita.cobrar();
        assertSame(EstadoCompletada.getInstancia(), cita.getEstado());
        assertThrows(ReglaNegocioException.class, cita::cancelar);
        assertThrows(ReglaNegocioException.class, cita::marcarNoAsistido);
    }

    @Test
    void modificarCitaSoloSePermiteEnEstadoPendienteYReiniciaRecordatorios() {
        Cita cita = nuevaCitaPendiente();
        cita.setAvisada24h(true);
        cita.setAvisada1h(true);
        assertTrue(cita.permiteModificar());

        Empleado otroProfesional = new Empleado(4L, "Luis", "Estilista", "600000004", "luis@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1));
        FranjaHoraria nuevaFranja = new FranjaHoraria(
                LocalDateTime.of(2026, 12, 31, 11, 0),
                LocalDateTime.of(2026, 12, 31, 11, 30));

        cita.modificar(otroProfesional, nuevaFranja);

        assertSame(EstadoPendiente.getInstancia(), cita.getEstado());
        assertSame(otroProfesional, cita.getProfesional());
        assertEquals(nuevaFranja, cita.getFranja());
        assertFalse(cita.isAvisada24h());
        assertFalse(cita.isAvisada1h());

        cita.cancelar();
        assertFalse(cita.permiteModificar());
        assertThrows(ReglaNegocioException.class, () -> cita.modificar(otroProfesional, nuevaFranja));
    }
}
