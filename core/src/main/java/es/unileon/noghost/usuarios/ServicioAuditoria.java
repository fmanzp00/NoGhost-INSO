package es.unileon.noghost.usuarios;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.persistencia.AuditoriaDAO;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.logging.Logger;

/**
 * Registra las operaciones sensibles (RF-17, CU-17) en la base de datos y en el fichero de log.
 *
 * <p>Es un <b>Singleton</b>: toda la aplicación escribe en el mismo registro a través de
 * {@link #getInstancia()}. El constructor es {@code protected} para que los tests puedan crear
 * una instancia con un DAO falso ({@code new ServicioAuditoria(dao, sesion, reloj) {}}); fuera
 * de este paquete nadie puede hacer {@code new ServicioAuditoria(...)} directamente.
 *
 * <p>Si quien llama no dice quién hizo la operación, se toma el usuario de la
 * {@link SesionUsuario}. Si la base de datos falla, la entrada ya está en el log: se anota la
 * incidencia y no se interrumpe la operación del usuario.
 */
public class ServicioAuditoria {

    /** Logger propio: sus líneas van al mismo fichero de log que el resto, con este nombre. */
    private static final Logger REGISTRO = Logger.getLogger("es.unileon.noghost.auditoria");
    private static final Logger LOG = Logger.getLogger(ServicioAuditoria.class.getName());

    /** Tamaño de las columnas de texto largo de registro_auditoria. */
    static final int MAXIMO_TEXTO = 500;

    private static ServicioAuditoria instancia;

    private final AuditoriaDAO auditoriaDAO;
    private final SesionUsuario sesion;
    private final Clock reloj;

    protected ServicioAuditoria(AuditoriaDAO auditoriaDAO, SesionUsuario sesion, Clock reloj) {
        this.auditoriaDAO = Objects.requireNonNull(auditoriaDAO, "auditoriaDAO");
        this.sesion = Objects.requireNonNull(sesion, "sesion");
        this.reloj = Objects.requireNonNull(reloj, "reloj");
    }

    /** El registro de auditoría único de la aplicación. */
    public static synchronized ServicioAuditoria getInstancia() {
        if (instancia == null) {
            instancia = new ServicioAuditoria(new AuditoriaDAO(), SesionUsuario.getInstancia(),
                    Clock.systemDefaultZone());
        }
        return instancia;
    }

    /**
     * Registra una operación hecha por el usuario de la sesión.
     *
     * @param accion    qué se hizo, por ejemplo {@code CIERRE_SESION}
     * @param entidad   sobre qué, por ejemplo {@code usuario:3}
     * @param resultado {@link RegistroAuditoria#CORRECTO} o {@link RegistroAuditoria#RECHAZADO}
     */
    public void registrar(String accion, String entidad, String resultado) {
        guardar(new RegistroAuditoria(null, ahora(), ejecutorDeLaSesion(), accion, entidad,
                null, null, null, resultado));
    }

    /**
     * Registra un cambio hecho por el usuario de la sesión, con el valor de antes y el de después.
     *
     * @param justificacion motivo del cambio, o {@code null}
     */
    public void registrarCambio(String accion, String entidad, String antes, String despues,
            String justificacion) {
        registrarCambio(ejecutorDeLaSesion(), accion, entidad, antes, despues, justificacion,
                RegistroAuditoria.CORRECTO);
    }

    /**
     * La forma completa, para cuando el ejecutor no es el de la sesión: un cliente en Telegram,
     * o un intento de acceso de alguien que todavía no ha entrado.
     *
     * @param idEjecutor quién lo hizo, o {@code null} si no se sabe
     */
    public void registrarCambio(Long idEjecutor, String accion, String entidad, String antes,
            String despues, String justificacion, String resultado) {
        guardar(new RegistroAuditoria(null, ahora(), idEjecutor, accion, entidad,
                recortar(antes), recortar(despues), recortar(justificacion), resultado));
    }

    private void guardar(RegistroAuditoria registro) {
        REGISTRO.info(() -> describir(registro));
        try {
            auditoriaDAO.insertar(registro);
        } catch (PersistenciaException e) {
            // CU-17: la entrada ya está en el log; se anota que no llegó a la BD.
            LOG.severe("No se pudo guardar en la BD el registro de auditoría "
                    + registro.tipoAccion() + " sobre " + registro.entidadAfectada()
                    + ": queda solo en el fichero de log");
        }
    }

    private Long ejecutorDeLaSesion() {
        return sesion.estaIniciada() ? sesion.getUsuario().getId() : null;
    }

    private LocalDateTime ahora() {
        return LocalDateTime.now(reloj);
    }

    static String recortar(String texto) {
        return texto == null || texto.length() <= MAXIMO_TEXTO
                ? texto : texto.substring(0, MAXIMO_TEXTO);
    }

    private static String describir(RegistroAuditoria r) {
        StringBuilder linea = new StringBuilder()
                .append(r.tipoAccion()).append(' ').append(r.entidadAfectada())
                .append(" por ").append(r.idEjecutor() == null ? "desconocido"
                        : "usuario " + r.idEjecutor())
                .append(": ").append(r.resultado());
        if (r.valorAnterior() != null || r.valorNuevo() != null) {
            linea.append(" [").append(r.valorAnterior()).append(" -> ")
                    .append(r.valorNuevo()).append(']');
        }
        if (r.justificacion() != null) {
            linea.append(" (").append(r.justificacion()).append(')');
        }
        return linea.toString();
    }
}
