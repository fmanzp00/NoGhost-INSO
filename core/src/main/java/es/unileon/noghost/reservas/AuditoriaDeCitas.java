package es.unileon.noghost.reservas;

import es.unileon.noghost.usuarios.RegistroAuditoria;
import es.unileon.noghost.usuarios.ServicioAuditoria;
import es.unileon.noghost.usuarios.SesionUsuario;
import java.util.Objects;

/**
 * Observador que deja en la auditoría (RF-17) cada cambio de cita: {@code CITA_CANCELADA},
 * {@code CITA_NO_ASISTIDA}...
 *
 * <p>Quién lo hizo: si lo hizo el local, el empleado de la sesión; si lo hizo el cliente (por
 * ejemplo desde Telegram, donde no hay sesión de escritorio), el propio cliente.
 *
 * <p>Vive en {@code reservas} y no en {@code usuarios} para que {@link ServicioAuditoria} no
 * dependa de las citas: el paquete de reservas usa el de usuarios, nunca al revés.
 */
public class AuditoriaDeCitas implements ObservadorCita {

    private final ServicioAuditoria auditoria;
    private final SesionUsuario sesion;

    public AuditoriaDeCitas() {
        this(ServicioAuditoria.getInstancia(), SesionUsuario.getInstancia());
    }

    /** Para los tests. */
    public AuditoriaDeCitas(ServicioAuditoria auditoria, SesionUsuario sesion) {
        this.auditoria = Objects.requireNonNull(auditoria, "auditoria");
        this.sesion = Objects.requireNonNull(sesion, "sesion");
    }

    @Override
    public void actualizar(EventoCita evento) {
        Long ejecutor;
        if (evento.porLocal()) {
            ejecutor = sesion.estaIniciada() ? sesion.getUsuario().getId() : null;
        } else {
            ejecutor = evento.destinatario().getId();
        }
        auditoria.registrarCambio(ejecutor, "CITA_" + evento.tipo().name(),
                "cita:" + evento.idCita(), null, evento.tipo().name(), evento.motivo(),
                RegistroAuditoria.CORRECTO);
    }
}
