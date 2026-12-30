package es.unileon.noghost.reservas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class ReservaBuilderTest {

    private static final ZoneId ZONA = ZoneId.of("Europe/Madrid");
    private static final Clock RELOJ_FIJO =
            Clock.fixed(Instant.parse("2026-12-26T10:00:00Z"), ZONA);

    private static Cliente clientePrueba() {
        return new Cliente(3L, "Carlos", "Cliente", "600000003", "cliente@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.ESCRITORIO, false);
    }

    private static Empleado empleadaPrueba() {
        return new Empleado(2L, "Eva", "Empleada", "600000002", "empleado@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1));
    }

    private static Servicio servicioCorte() {
        return new Servicio(1L, "Corte de pelo", 30, new BigDecimal("15.00"), true);
    }

    @Test
    void builderConstruyeCitaPendientePasoAPasoConPrecioEnDinero() {
        FranjaHoraria franja = FranjaHoraria.de(
                LocalDate.of(2026, 12, 28), LocalTime.of(11, 0), LocalTime.of(11, 30));

        Cita cita = new ReservaBuilder(clientePrueba(), Canal.ESCRITORIO, RELOJ_FIJO)
                .conServicio(servicioCorte())
                .conProfesional(empleadaPrueba())
                .enFranja(franja)
                .construir();

        assertNotNull(cita.getCodigo());
        assertTrue(cita.getCodigo().startsWith("NG-"));
        assertSame(EstadoPendiente.getInstancia(), cita.getEstado());
        assertEquals("Pendiente", cita.getEstado().getNombre());
        assertEquals(Dinero.euros("15.00"), cita.getPrecioAplicado());
        assertEquals(LocalDateTime.now(RELOJ_FIJO), cita.getFechaCreacion());
        assertTrue(cita.ocupaHueco());
    }

    @Test
    void reservaBuilderNoConstruyeSinServicioProfesionalOFranjaValida() {
        FranjaHoraria franja30 = FranjaHoraria.de(
                LocalDate.of(2026, 12, 28), LocalTime.of(11, 0), LocalTime.of(11, 30));

        ReservaBuilder sinServicio = new ReservaBuilder(clientePrueba(), Canal.ESCRITORIO, RELOJ_FIJO)
                .conProfesional(empleadaPrueba())
                .enFranja(franja30);
        assertThrows(ReglaNegocioException.class, sinServicio::construir);
        assertThrows(ReglaNegocioException.class, sinServicio::calcularPrecio);

        ReservaBuilder sinProfesional = new ReservaBuilder(clientePrueba(), Canal.ESCRITORIO, RELOJ_FIJO)
                .conServicio(servicioCorte())
                .enFranja(franja30);
        assertThrows(ReglaNegocioException.class, sinProfesional::construir);

        ReservaBuilder sinFranja = new ReservaBuilder(clientePrueba(), Canal.ESCRITORIO, RELOJ_FIJO)
                .conServicio(servicioCorte())
                .conProfesional(empleadaPrueba());
        assertThrows(ReglaNegocioException.class, sinFranja::construir);

        Servicio inactivo = new Servicio(4L, "Depilación de cejas", 15, new BigDecimal("8.50"), false);
        assertThrows(ReglaNegocioException.class,
                () -> new ReservaBuilder(clientePrueba(), Canal.ESCRITORIO, RELOJ_FIJO).conServicio(inactivo));

        FranjaHoraria franja60 = FranjaHoraria.de(
                LocalDate.of(2026, 12, 28), LocalTime.of(11, 0), LocalTime.of(12, 0));
        ReservaBuilder duracionDistinta = new ReservaBuilder(clientePrueba(), Canal.ESCRITORIO, RELOJ_FIJO)
                .conServicio(servicioCorte())
                .conProfesional(empleadaPrueba())
                .enFranja(franja60);
        assertThrows(ReglaNegocioException.class, duracionDistinta::construir);
    }

    @Test
    void losCincoEstadosDeCitaSonSingletonsYCoincidenConLosNombresDeAgenda() {
        assertSame(EstadoPendiente.getInstancia(), EstadoCita.desdeNombre("Pendiente"));
        assertSame(EstadoCompletada.getInstancia(), EstadoCita.desdeNombre("Completada"));
        assertSame(EstadoCancelada.getInstancia(), EstadoCita.desdeNombre("Cancelada"));
        assertSame(EstadoNoAsistido.getInstancia(), EstadoCita.desdeNombre("No asistido"));
        assertSame(EstadoCanceladaSinCargo.getInstancia(), EstadoCita.desdeNombre("Cancelada sin cargo"));

        Cita cita = new ReservaBuilder(clientePrueba(), Canal.ESCRITORIO, RELOJ_FIJO)
                .conServicio(servicioCorte())
                .conProfesional(empleadaPrueba())
                .enFranja(FranjaHoraria.de(LocalDate.of(2026, 12, 28), LocalTime.of(11, 0), LocalTime.of(11, 30)))
                .construir();
        cita.cambiarEstado(EstadoCancelada.getInstancia());
        assertFalse(cita.ocupaHueco());
    }
}
