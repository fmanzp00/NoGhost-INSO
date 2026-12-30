package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.mensajeria.AvisoDelPanel;
import es.unileon.noghost.persistencia.NotificacionDAO;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import es.unileon.noghost.usuarios.SesionUsuario;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** RF-22: cada cliente ve solo su panel de avisos, y el personal no tiene panel. */
class ControladorAvisosTest {

    private static final LocalDate ALTA = LocalDate.of(2026, 12, 1);
    private static final Cliente CARLOS = new Cliente(3L, "Carlos", "Cliente", "600000003",
            "cliente@noghost.local", true, null, EstadoCuenta.ACTIVA, ALTA, Canal.ESCRITORIO, false);
    private static final Empleado EVA = new Empleado(2L, "Eva", "Empleada", "600000002",
            "empleado@noghost.local", true, null, EstadoCuenta.ACTIVA, ALTA);

    private final SesionUsuario sesion = SesionUsuario.getInstancia();
    private final PanelFalso panel = new PanelFalso();
    private final ControladorAvisos controlador = new ControladorAvisos(panel, sesion);

    @AfterEach
    void cerrarSesion() {
        sesion.cerrar();
    }

    @Test
    void elClienteVeSusAvisosYCuantosNoHaVisto() {
        sesion.iniciar(CARLOS, Set.of("RESERVA_PROPIA"));

        assertEquals(1, controlador.misAvisos().size());
        assertEquals(1, controlador.sinVer());
        assertEquals(List.of(3L, 3L), panel.clientesConsultados);
    }

    @Test
    void alAbrirElPanelSusAvisosQuedanVistos() {
        sesion.iniciar(CARLOS, Set.of("RESERVA_PROPIA"));

        controlador.marcarVistos();

        assertEquals(0, controlador.sinVer());
    }

    @Test
    void elPersonalNoTienePanelDeAvisos() {
        sesion.iniciar(EVA, Set.of("AGENDA_VER"));

        ReglaNegocioException e =
                assertThrows(ReglaNegocioException.class, controlador::misAvisos);
        assertEquals(ControladorAvisos.SOLO_CLIENTES, e.getMessage());
    }

    @Test
    void sinSesionNoHayPanel() {
        assertThrows(ReglaNegocioException.class, controlador::sinVer);
    }

    /** Un cliente 3 con un aviso sin ver. */
    private static final class PanelFalso extends NotificacionDAO {
        final List<Long> clientesConsultados = new ArrayList<>();
        int sinVer = 1;

        @Override
        public List<AvisoDelPanel> delPanel(long idCliente) {
            clientesConsultados.add(idCliente);
            return List.of(new AvisoDelPanel(1L, "PERSONALIZADO", "Hola",
                    LocalDateTime.of(2026, 12, 28, 12, 0), sinVer == 0, false));
        }

        @Override
        public int contarSinMostrar(long idCliente) {
            clientesConsultados.add(idCliente);
            return sinVer;
        }

        @Override
        public int marcarMostradas(long idCliente) {
            int marcados = sinVer;
            sinVer = 0;
            return marcados;
        }
    }
}
