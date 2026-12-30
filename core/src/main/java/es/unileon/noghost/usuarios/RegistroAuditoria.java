package es.unileon.noghost.usuarios;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Una entrada del registro de auditoría (RF-17, CU-17): quién hizo qué, sobre qué, cuándo y con
 * qué resultado. Es inmutable, igual que su fila en la base de datos.
 *
 * @param id              identificador en la BD ({@code null} hasta que se guarda)
 * @param fechaHora       sello temporal
 * @param idEjecutor      usuario que hizo la operación ({@code null} si no se sabe)
 * @param tipoAccion      qué se hizo, por ejemplo {@code INICIO_SESION} o {@code CITA_CANCELADA}
 * @param entidadAfectada sobre qué, por ejemplo {@code usuario:3} o {@code cita:12}
 * @param valorAnterior   valor antes del cambio, si lo hay
 * @param valorNuevo      valor después del cambio, si lo hay
 * @param justificacion   motivo, si lo hay
 * @param resultado       {@link #CORRECTO} o {@link #RECHAZADO}
 */
public record RegistroAuditoria(Long id, LocalDateTime fechaHora, Long idEjecutor,
        String tipoAccion, String entidadAfectada, String valorAnterior, String valorNuevo,
        String justificacion, String resultado) {

    public static final String CORRECTO = "CORRECTO";
    public static final String RECHAZADO = "RECHAZADO";

    public RegistroAuditoria {
        Objects.requireNonNull(fechaHora, "fechaHora");
        Objects.requireNonNull(tipoAccion, "tipoAccion");
        Objects.requireNonNull(entidadAfectada, "entidadAfectada");
        Objects.requireNonNull(resultado, "resultado");
    }

    /** La misma entrada con el id que le ha dado la base de datos. */
    public RegistroAuditoria conId(long nuevoId) {
        return new RegistroAuditoria(nuevoId, fechaHora, idEjecutor, tipoAccion, entidadAfectada,
                valorAnterior, valorNuevo, justificacion, resultado);
    }
}
