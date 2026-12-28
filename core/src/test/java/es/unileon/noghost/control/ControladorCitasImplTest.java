package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.antighosting.Penalizacion;
import es.unileon.noghost.antighosting.PoliticaAntiGhosting;
import es.unileon.noghost.antighosting.TipoPenalizacion;
import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.Porcentaje;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.pagos.ServicioCobrosFalso;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.reservas.EstadoCancelada;
import es.unileon.noghost.reservas.EstadoNoAsistido;
import es.unileon.noghost.reservas.EstadoPendiente;
import es.unileon.noghost.reservas.EventoCita;
import es.unileon.noghost.reservas.PublicadorEventos;
import es.unileon.noghost.reservas.TipoEvento;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ControladorCitasImplTest {

    private static final ZoneId ZONA = ZoneId.of("Europe/Madrid");
    // Martes 29/12/2026 a las 10:00 en Madrid (09:00Z).
    private static final Clock RELOJ_FIJO =
            Clock.fixed(Instant.parse("2026-12-29T09:00:00Z"), ZONA);

    private Cliente carlos;
    private Empleado eva;
    private Servicio corte;
    private Map<Long, Cita> citas;
    private Map<Long, Penalizacion> penalizacionesPorCita;
    private ServicioCobrosFalso cobros;
    private List<EventoCita> eventos;
    private ControladorCitasImpl controlador;

    @BeforeEach
    void preparar() {
        carlos = new Cliente(3L, "Carlos", "Cliente", "600000003", "cliente@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.ESCRITORIO, false);
        eva = new Empleado(2L, "Eva", "Empleada", "600000002", "empleado@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1));
        corte = new Servicio(1L, "Corte", 30, new BigDecimal("20.00"), true);
        citas = new LinkedHashMap<>();
        penalizacionesPorCita = new LinkedHashMap<>();
        cobros = new ServicioCobrosFalso(RELOJ_FIJO);
        eventos = new ArrayList<>();

        PublicadorEventos publicador = new PublicadorEventos();
        publicador.suscribir(eventos::add);

        controlador = new ControladorCitasImpl(
                id -> Optional.ofNullable(citas.get(id)),
                idCliente -> citas.values().stream()
                        .filter(c -> c.getCliente().getId().equals(idCliente))
                        .toList(),
                cita -> citas.put(cita.getId(), cita),
                idCita -> Optional.ofNullable(penalizacionesPorCita.get(idCita)),
                penalizacion -> {
                    if (penalizacion.getId() == 0) {
                        penalizacion.asignarId(penalizacionesPorCita.size() + 1L);
                    }
                    penalizacionesPorCita.put(penalizacion.getIdCita(), penalizacion);
                },
                penalizacion -> penalizacionesPorCita.put(penalizacion.getIdCita(), penalizacion),
                new PoliticaAntiGhosting(RELOJ_FIJO),
                cobros,
                publicador,
                new ControladorCitasImpl.EjecutorTransaccion() {
                    @Override
                    public <T> T ejecutar(Supplier<T> operacion) {
                        return operacion.get();
                    }
                });
    }

    private Cita registrarCita(long id, LocalDateTime inicio) {
        Cita cita = new Cita(
                id, "NG-2026-000000" + id, carlos, corte, eva,
                new FranjaHoraria(inicio, inicio.plusMinutes(30)),
                Canal.ESCRITORIO, Dinero.euros("20.00"), null, null,
                LocalDateTime.of(2026, 12, 28, 9, 0),
                EstadoPendiente.getInstancia(), false, false);
        citas.put(id, cita);
        return cita;
    }

    @Test
    void cancelarConMasDe24HorasNoGeneraPenalizacionYPublicaEvento() {
        Cita cita = registrarCita(10L, LocalDateTime.of(2026, 12, 30, 11, 0));

        Optional<Penalizacion> penalizacion = controlador.confirmarCancelacion(10L, false, null);

        assertTrue(penalizacion.isEmpty());
        assertSame(EstadoCancelada.getInstancia(), cita.getEstado());
        assertEquals(BigDecimal.ZERO, cobros.deudaDe(carlos.getId()));
        assertEquals(1, eventos.size());
        assertEquals(TipoEvento.CANCELADA, eventos.getFirst().tipo());
        assertFalse(eventos.getFirst().porLocal());
    }

    @Test
    void cancelarConMenosDe24HorasAplica50PorCientoYAcumulaDeuda() {
        Cita cita = registrarCita(11L, LocalDateTime.of(2026, 12, 30, 9, 0));

        DetalleCita detalleAntes = controlador.consultarDetalle(11L);
        assertEquals(Porcentaje.de(50), detalleAntes.porcentajeSiCancela());
        assertEquals(Dinero.euros("10.00"), detalleAntes.costeSiCancela());

        Optional<Penalizacion> resultado = controlador.confirmarCancelacion(11L, false, "Urgencia");

        assertTrue(resultado.isPresent());
        assertEquals(TipoPenalizacion.CANCELACION_TARDIA, resultado.get().getTipo());
        assertEquals(Dinero.euros("10.00"), resultado.get().getImporteDinero());
        assertEquals(new BigDecimal("10.00"), cobros.deudaDe(carlos.getId()));
        assertSame(EstadoCancelada.getInstancia(), cita.getEstado());
        assertEquals(1, eventos.size());
        assertEquals(TipoEvento.CANCELADA, eventos.getFirst().tipo());
    }

    @Test
    void marcarInasistenciaAplica75PorCientoYPublicaEventoPorLocal() {
        Cita cita = registrarCita(12L, LocalDateTime.of(2026, 12, 29, 9, 0));

        Optional<Penalizacion> resultado = controlador.confirmarInasistencia(12L, "No se presentó");

        assertTrue(resultado.isPresent());
        assertEquals(TipoPenalizacion.INASISTENCIA, resultado.get().getTipo());
        assertEquals(Dinero.euros("15.00"), resultado.get().getImporteDinero());
        assertEquals(new BigDecimal("15.00"), cobros.deudaDe(carlos.getId()));
        assertSame(EstadoNoAsistido.getInstancia(), cita.getEstado());
        assertEquals(1, eventos.size());
        assertEquals(TipoEvento.NO_ASISTIDA, eventos.getFirst().tipo());
        assertTrue(eventos.getFirst().porLocal());
    }

    @Test
    void cancelarUnaCitaYaCanceladaLanzaExcepcionSinPublicarNiCobrar() {
        registrarCita(13L, LocalDateTime.of(2026, 12, 30, 12, 0));
        controlador.confirmarCancelacion(13L, false, null);
        eventos.clear();

        assertThrows(ReglaNegocioException.class,
                () -> controlador.confirmarCancelacion(13L, false, null));
        assertThrows(ReglaNegocioException.class,
                () -> controlador.confirmarInasistencia(13L, "Error"));
        assertTrue(eventos.isEmpty());
        assertEquals(BigDecimal.ZERO, cobros.deudaDe(carlos.getId()));
    }
}
