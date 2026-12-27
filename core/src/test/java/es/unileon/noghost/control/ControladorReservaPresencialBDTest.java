package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.DAOBase;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.GestorConexiones;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.persistencia.CitaDAO;
import es.unileon.noghost.persistencia.ConsentimientoDAO;
import es.unileon.noghost.persistencia.UsuarioDAO;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.reservas.ClienteBloqueadoException;
import es.unileon.noghost.usuarios.SesionUsuario;
import es.unileon.noghost.usuarios.Usuario;
import java.sql.PreparedStatement;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Reserva presencial contra la MariaDB local, con los datos de prueba (Eva, id 2, con turno de
 * lunes a sábado). Todo va en una transacción que se deshace al final: no queda ningún cliente,
 * cita ni registro de prueba. Si la BD no está o le faltan las tablas, los tests se saltan.
 */
class ControladorReservaPresencialBDTest {

    private static final String TELEFONO = "699999996";
    private static final long EVA = 2L;
    private static final long CORTE = 1L;

    private final UsuarioDAO usuarios = new UsuarioDAO();
    private final CitaDAO citas = new CitaDAO();
    private final SesionUsuario sesion = SesionUsuario.getInstancia();

    @BeforeEach
    void comprobarBDeIniciarSesionComoEva() {
        Usuario eva;
        try {
            new ConsentimientoDAO().haAceptado(0);
            citas.deCliente(0L);
            eva = usuarios.buscarPorId(EVA).orElse(null);
        } catch (PersistenciaException e) {
            eva = null;
        }
        assumeTrue(eva != null, "BD no disponible o sin datos de prueba en " + citas.destino()
                + ": carga 20-reservas.sql y 92-reservas-prueba.sql");
        sesion.iniciar(eva, usuarios.cargarPermisos(eva.getRol()));
    }

    @AfterEach
    void sinSesion() {
        sesion.cerrar();
    }

    @Test
    void altaYReservaDeUnClienteQueLlamaPorTelefono() {
        enTransaccionDeshecha(() -> {
            ControladorReservaPresencial controlador = new ControladorReservaPresencial();
            assertTrue(controlador.buscarCliente(TELEFONO).isEmpty());

            FichaCliente ficha = controlador.darDeAlta("Prueba", "Presencial", TELEFONO,
                    Canal.TELEFONICA, true);
            controlador.iniciarReserva(ficha, Canal.TELEFONICA);
            controlador.seleccionarServicio(CORTE);
            List<FranjaHoraria> huecos = controlador.seleccionarDia(proximoMartes(), EVA);
            assertFalse(huecos.isEmpty());
            controlador.seleccionarHora(huecos.getFirst());
            Cita cita = controlador.confirmar();

            Cita leida = citas.buscar(cita.getId()).orElseThrow();
            assertEquals(ficha.cliente().getId(), leida.getCliente().getId());
            assertEquals(Canal.TELEFONICA, leida.getCanal());
            assertEquals(EVA, leida.getRegistradaPor().getId());
            assertEquals(0, controlador.buscarCliente(TELEFONO).orElseThrow().inasistencias());
        });
    }

    @Test
    void lasInasistenciasSeCuentanDesdeLasCitasNoAsistidas() {
        enTransaccionDeshecha(() -> {
            ControladorReservaPresencial controlador = new ControladorReservaPresencial();
            FichaCliente ficha = controlador.darDeAlta("Prueba", "Faltona", TELEFONO,
                    Canal.PRESENCIAL, true);
            LocalDate dia = proximoMartes();
            for (int i = 0; i < 3; i++) {
                controlador.iniciarReserva(ficha, Canal.PRESENCIAL);
                controlador.seleccionarServicio(CORTE);
                controlador.seleccionarHora(controlador.seleccionarDia(dia, EVA).getFirst());
                new CambioDeEstado().marcarNoAsistida(controlador.confirmar().getId());
            }

            FichaCliente otraVez = controlador.buscarCliente(TELEFONO).orElseThrow();
            assertEquals(3, otraVez.inasistencias());
            assertThrows(ClienteBloqueadoException.class,
                    () -> controlador.iniciarReserva(otraVez, Canal.PRESENCIAL));
        });
    }

    /** Un martes a más de una semana vista: tiene turno de mañana y tarde y no choca con la semilla. */
    private static LocalDate proximoMartes() {
        LocalDate dia = LocalDate.now().plusDays(8);
        while (dia.getDayOfWeek() != DayOfWeek.TUESDAY) {
            dia = dia.plusDays(1);
        }
        return dia;
    }

    /** Ejecuta las comprobaciones en una transacción y la deshace, para no dejar datos. */
    private static void enTransaccionDeshecha(Runnable comprobaciones) {
        RuntimeException deshacer = new RuntimeException("deshacer el test");
        RuntimeException lanzada = assertThrows(RuntimeException.class,
                () -> GestorConexiones.getInstancia().enTransaccion(() -> {
                    comprobaciones.run();
                    throw deshacer;
                }));
        if (lanzada != deshacer) {
            throw lanzada;
        }
    }

    /** Hasta que llegue RF-02 (marcar inasistencia), el estado se cambia con SQL. */
    private static final class CambioDeEstado extends DAOBase {
        void marcarNoAsistida(long idCita) {
            ejecutar("marcar no asistida en prueba", conexion -> {
                try (PreparedStatement sentencia = conexion.prepareStatement(
                        "UPDATE cita SET estado = 'No asistido' WHERE id = ?")) {
                    sentencia.setLong(1, idCita);
                    return sentencia.executeUpdate();
                }
            });
        }
    }
}
