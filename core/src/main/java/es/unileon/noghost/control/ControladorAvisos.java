package es.unileon.noghost.control;

import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.mensajeria.AvisoDelPanel;
import es.unileon.noghost.persistencia.NotificacionDAO;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.SesionUsuario;
import java.util.List;
import java.util.Objects;

/**
 * Panel de avisos del cliente en la app (RF-22): sus avisos, cuántos no ha visto y marcarlos
 * como vistos. Siempre es el panel del cliente de la sesión, nunca el de otro.
 */
public class ControladorAvisos {

    static final String SOLO_CLIENTES = "Solo los clientes tienen panel de avisos.";

    private final NotificacionDAO notificacionDAO;
    private final SesionUsuario sesion;

    public ControladorAvisos() {
        this(new NotificacionDAO(), SesionUsuario.getInstancia());
    }

    /** Para los tests: un panel sin BD. */
    ControladorAvisos(NotificacionDAO notificacionDAO, SesionUsuario sesion) {
        this.notificacionDAO = Objects.requireNonNull(notificacionDAO, "notificacionDAO");
        this.sesion = Objects.requireNonNull(sesion, "sesion");
    }

    /** Los avisos del cliente, del más nuevo al más antiguo. */
    public List<AvisoDelPanel> misAvisos() {
        return notificacionDAO.delPanel(idCliente());
    }

    /** Cuántos avisos no ha visto todavía (el número del botón «Avisos»). */
    public int sinVer() {
        return notificacionDAO.contarSinMostrar(idCliente());
    }

    /** El cliente ha abierto el panel: todos sus avisos quedan vistos. */
    public void marcarVistos() {
        notificacionDAO.marcarMostradas(idCliente());
    }

    private long idCliente() {
        if (!sesion.estaIniciada() || !(sesion.getUsuario() instanceof Cliente cliente)) {
            throw new ReglaNegocioException(SOLO_CLIENTES);
        }
        return cliente.getId();
    }
}
