package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.antighosting.EstadoPenalizacion;
import es.unileon.noghost.antighosting.Penalizacion;
import es.unileon.noghost.antighosting.TipoPenalizacion;
import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.Porcentaje;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.reservas.EstadoCancelada;
import es.unileon.noghost.reservas.EstadoCanceladaSinCargo;
import es.unileon.noghost.reservas.EstadoCita;
import es.unileon.noghost.reservas.EstadoCompletada;
import es.unileon.noghost.reservas.EstadoNoAsistido;
import es.unileon.noghost.reservas.EstadoPendiente;
import es.unileon.noghost.reservas.EventoCita;
import es.unileon.noghost.reservas.PublicadorEventos;
import es.unileon.noghost.reservas.TipoEvento;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ControladorAdministracionTest {

    private Cliente carlos;
    private Empleado eva;
    private Servicio corte;
    private Map<Long, Cita> citas;
    private Map<Long, Penalizacion> penalizaciones;
    private List<EventoCita> eventos;
    private OperacionesAdministracion controlador;

    @BeforeEach
    void preparar() {
        carlos = new Cliente(3L, "Carlos", "Cliente", "600000003", "cliente@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.ESCRITORIO, false);
        eva = new Empleado(2L, "Eva", "Empleada", "600000002", "empleado@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1));
        corte = new Servicio(1L, "Corte", 30, new BigDecimal("20.00"), true);
        citas = new LinkedHashMap<>();
        penalizaciones = new LinkedHashMap<>();
        eventos = new ArrayList<>();

        PublicadorEventos publicador = new PublicadorEventos();
        publicador.suscribir(eventos::add);

        controlador = new ControladorAdministracion(
                id -> Optional.ofNullable(citas.get(id)),
                cita -> citas.put(cita.getId(), cita),
                idCita -> Optional.ofNullable(penalizaciones.get(idCita)),
                p -> penalizaciones.put(p.getIdCita(), p),
                publicador,
                ControladorAdministracion.transaccionDirecta());
    }

    private Cita crearCita(long id, EstadoCita estado) {
        Cita cita = new Cita(
                id, "NG-2027-000000" + id, carlos, corte, eva,
                new FranjaHoraria(
                        LocalDateTime.of(2027, 1, 5, 10, 0),
                        LocalDateTime.of(2027, 1, 5, 10, 30)),
                Canal.ESCRITORIO, Dinero.euros("20.00"), null, null,
                LocalDateTime.of(2027, 1, 3, 9, 0),
                estado, false, false);
        citas.put(id, cita);
        return cita;
    }

    @Test
    void perdonarPenalizacionPendienteDejaCitaEnCanceladaSinCargoYAnulaLaDeuda() {
        crearCita(20L, EstadoNoAsistido.getInstancia());
        Penalizacion penalizacion = new Penalizacion(
                1L, 20L, carlos.getId(), TipoPenalizacion.INASISTENCIA, Porcentaje.de(75),
                Dinero.euros("15.00"), EstadoPenalizacion.PENDIENTE,
                LocalDateTime.of(2027, 1, 5, 11, 0), "No acudió");
        penalizaciones.put(20L, penalizacion);

        Cita resultado = controlador.perdonar(20L, "  Urgencia médica acreditada  ");

        assertSame(EstadoCanceladaSinCargo.getInstancia(), resultado.getEstado());
        assertEquals(EstadoPenalizacion.ANULADA, penalizacion.getEstado());
        assertFalse(penalizacion.estaPendiente());
        assertFalse(penalizacion.estaCobrada());
        assertEquals(1, eventos.size());
        assertEquals(TipoEvento.PERDONADA, eventos.getFirst().tipo());
        assertEquals("Urgencia médica acreditada", eventos.getFirst().motivo());
        assertTrue(eventos.getFirst().porLocal());
    }

    @Test
    void perdonarCitaCanceladaOPendienteSinPenalizacionTambienFunciona() {
        crearCita(21L, EstadoCancelada.getInstancia());
        crearCita(22L, EstadoPendiente.getInstancia());

        assertSame(EstadoCanceladaSinCargo.getInstancia(),
                controlador.perdonar(21L, "Causa mayor").getEstado());
        assertSame(EstadoCanceladaSinCargo.getInstancia(),
                controlador.perdonar(22L, "Aviso por fuerza mayor").getEstado());
        assertEquals(2, eventos.size());
    }

    @Test
    void rechazaJustificacionVaciaCitaInexistenteOEstadoNoPerdonable() {
        crearCita(23L, EstadoCompletada.getInstancia());
        crearCita(24L, EstadoCanceladaSinCargo.getInstancia());

        assertThrows(ReglaNegocioException.class, () -> controlador.perdonar(23L, "   "));
        assertThrows(ReglaNegocioException.class, () -> controlador.perdonar(999L, "Justificación"));
        assertThrows(ReglaNegocioException.class, () -> controlador.perdonar(23L, "Justificación"));
        assertThrows(ReglaNegocioException.class, () -> controlador.perdonar(24L, "Justificación"));
        assertTrue(eventos.isEmpty());
    }
}
