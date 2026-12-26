package es.unileon.noghost.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.DAOBase;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.reservas.EstadoCancelada;
import es.unileon.noghost.reservas.EstadoCita;
import es.unileon.noghost.reservas.EstadoPendiente;
import es.unileon.noghost.reservas.ReservaBuilder;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Pruebas de integración y concurrencia de {@link CitaDAO} y {@link DisponibilidadDAO} contra
 * MariaDB local ({@code db/init/20-reservas.sql} y {@code 92-reservas-prueba.sql}).
 * Si la BD no está en marcha, se saltan limpiamente.
 */
class CitaDAOTest {

    private static final LocalDate FECHA_PRUEBA = LocalDate.of(2027, 3, 15); // lunes

    private final CitaDAO citaDAO = new CitaDAO();
    private final DisponibilidadDAO disponibilidadDAO = new DisponibilidadDAO(citaDAO);
    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final ServicioDAO servicioDAO = new ServicioDAO();

    @BeforeEach
    void comprobarBaseDeDatosConTablasDeReservas() {
        boolean disponible;
        try {
            disponible = disponibilidadDAO.obtenerAforo() > 0;
        } catch (PersistenciaException e) {
            disponible = false;
        }
        assumeTrue(disponible, "BD no disponible o sin tablas de reservas en " + citaDAO.destino()
                + ": ejecuta «docker compose down -v && docker compose up -d db»");
        limpiarCitasDeFechaPrueba();
    }

    @AfterEach
    void limpiarTrasCadaPrueba() {
        limpiarCitasDeFechaPrueba();
    }

    @Test
    void guardaLeeListaPorClienteYConsultaEntreFechasLiberandoHuecoAlCancelar() {
        Cliente carlos = (Cliente) usuarioDAO.buscarPorCorreo("cliente@noghost.local").orElseThrow();
        Empleado eva = (Empleado) usuarioDAO.buscarPorCorreo("empleado@noghost.local").orElseThrow();
        Servicio corte = servicioDAO.listarActivos().getFirst();
        FranjaHoraria franja = FranjaHoraria.de(FECHA_PRUEBA, LocalTime.of(11, 0), LocalTime.of(11, 30));

        Cita cita = new ReservaBuilder(carlos, Canal.ESCRITORIO)
                .conServicio(corte)
                .conProfesional(eva)
                .enFranja(franja)
                .construir();

        assertTrue(citaDAO.insertarSiHayAforo(cita, disponibilidadDAO.obtenerAforo()));
        assertNotNull(cita.getId());

        Cita recuperada = citaDAO.buscar(cita.getId()).orElseThrow();
        assertEquals(cita.getCodigo(), recuperada.getCodigo());
        assertEquals(EstadoPendiente.getInstancia(), recuperada.getEstado());

        assertTrue(citaDAO.deCliente(carlos).stream().anyMatch(c -> c.getId().equals(cita.getId())));
        assertEquals(1, citaDAO.citasEntre(FECHA_PRUEBA, FECHA_PRUEBA).size());

        // Al pasar a Cancelada, el índice único con columna generada libera el hueco para otra cita.
        actualizarEstadoEnPrueba(cita.getId(), EstadoCancelada.getInstancia());
        Cita nuevaEnMismoHueco = new ReservaBuilder(carlos, Canal.ESCRITORIO)
                .conServicio(corte)
                .conProfesional(eva)
                .enFranja(franja)
                .construir();
        assertTrue(citaDAO.insertarSiHayAforo(nuevaEnMismoHueco, disponibilidadDAO.obtenerAforo()));
    }

    @Test
    void dosReservasSimultaneasDelMismoHuecoSoloEntraUna() throws Exception {
        Cliente carlos = (Cliente) usuarioDAO.buscarPorCorreo("cliente@noghost.local").orElseThrow();
        Empleado eva = (Empleado) usuarioDAO.buscarPorCorreo("empleado@noghost.local").orElseThrow();
        Servicio corte = servicioDAO.listarActivos().getFirst();
        FranjaHoraria mismoHueco = FranjaHoraria.de(FECHA_PRUEBA, LocalTime.of(12, 0), LocalTime.of(12, 30));
        int aforo = disponibilidadDAO.obtenerAforo();

        Cita primera = new ReservaBuilder(carlos, Canal.ESCRITORIO)
                .conServicio(corte)
                .conProfesional(eva)
                .enFranja(mismoHueco)
                .construir();
        Cita segunda = new ReservaBuilder(carlos, Canal.TELEGRAM)
                .conServicio(corte)
                .conProfesional(eva)
                .enFranja(mismoHueco)
                .construir();

        CountDownLatch preparados = new CountDownLatch(2);
        CountDownLatch salida = new CountDownLatch(1);
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> tarea1 = () -> {
                preparados.countDown();
                salida.await(5, TimeUnit.SECONDS);
                return new CitaDAO().insertarSiHayAforo(primera, aforo);
            };
            Callable<Boolean> tarea2 = () -> {
                preparados.countDown();
                salida.await(5, TimeUnit.SECONDS);
                return new CitaDAO().insertarSiHayAforo(segunda, aforo);
            };
            Future<Boolean> r1 = hilos.submit(tarea1);
            Future<Boolean> r2 = hilos.submit(tarea2);
            assertTrue(preparados.await(5, TimeUnit.SECONDS));
            salida.countDown();

            int insertadas = (r1.get(10, TimeUnit.SECONDS) ? 1 : 0)
                    + (r2.get(10, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, insertadas, "Exactamente una de las dos reservas concurrentes debe entrar");
            assertEquals(1, citaDAO.citasActivasDelDia(FECHA_PRUEBA).size());
        } finally {
            hilos.shutdownNow();
        }
    }

    private static void limpiarCitasDeFechaPrueba() {
        new AuxiliarLimpieza().borrarDia(FECHA_PRUEBA);
    }

    private static void actualizarEstadoEnPrueba(long idCita, EstadoCita estado) {
        new AuxiliarLimpieza().cambiarEstado(idCita, estado.getNombre());
    }

    private static final class AuxiliarLimpieza extends DAOBase {
        void borrarDia(LocalDate dia) {
            try {
                ejecutar("limpiar citas de prueba", conexion -> {
                    try (PreparedStatement sentencia = conexion.prepareStatement(
                            "DELETE FROM cita WHERE DATE(inicio) = ?")) {
                        sentencia.setDate(1, java.sql.Date.valueOf(dia));
                        return sentencia.executeUpdate();
                    }
                });
            } catch (PersistenciaException e) {
                // Sin BD en marcha no hay nada que limpiar.
            }
        }

        void cambiarEstado(long idCita, String estado) {
            ejecutar("cambiar estado en prueba", conexion -> {
                try (PreparedStatement sentencia = conexion.prepareStatement(
                        "UPDATE cita SET estado = ? WHERE id = ?")) {
                    sentencia.setString(1, estado);
                    sentencia.setLong(2, idCita);
                    return sentencia.executeUpdate();
                }
            });
        }
    }
}
