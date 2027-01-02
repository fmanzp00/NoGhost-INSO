package es.unileon.noghost.antighosting;

import java.time.LocalDateTime;

/**
 * Registro de bloqueo de un cliente en la lista negra del establecimiento (RF-20, DCD Fig. 10).
 *
 * <p>Puede ser temporal (con {@code fechaFin} definida) o indefinido ({@code fechaFin == null}).
 */
public class Bloqueo {

    private Long id;
    private final long idCliente;
    private final String motivo;
    private final LocalDateTime fechaInicio;
    private final LocalDateTime fechaFin;
    private boolean activo;
    private LocalDateTime fechaLevantamiento;

    public Bloqueo(
            Long id,
            long idCliente,
            String motivo,
            LocalDateTime fechaInicio,
            LocalDateTime fechaFin,
            boolean activo,
            LocalDateTime fechaLevantamiento) {
        if (idCliente <= 0) {
            throw new IllegalArgumentException("El identificador del cliente debe ser positivo.");
        }
        if (motivo == null || motivo.isBlank()) {
            throw new IllegalArgumentException("El motivo del bloqueo es obligatorio.");
        }
        if (fechaInicio == null) {
            throw new IllegalArgumentException("La fecha de inicio del bloqueo es obligatoria.");
        }
        if (fechaFin != null && !fechaFin.isAfter(fechaInicio)) {
            throw new IllegalArgumentException("La fecha de fin del bloqueo debe ser posterior al inicio.");
        }
        this.id = id;
        this.idCliente = idCliente;
        this.motivo = motivo.strip();
        this.fechaInicio = fechaInicio;
        this.fechaFin = fechaFin;
        this.activo = activo;
        this.fechaLevantamiento = fechaLevantamiento;
    }

    /** Crea un nuevo bloqueo activo desde {@code inicio} hasta {@code fin} (o indefinido si es nulo). */
    public static Bloqueo nuevo(long idCliente, String motivo, LocalDateTime inicio, LocalDateTime fin) {
        return new Bloqueo(null, idCliente, motivo, inicio, fin, true, null);
    }

    /** Lo asigna el DAO al insertar el bloqueo por primera vez. */
    public void asignarId(long nuevoId) {
        if (id != null) {
            throw new IllegalStateException("El bloqueo ya tiene asignado el id " + id + ".");
        }
        this.id = nuevoId;
    }

    /** Indica si el bloqueo sigue impidiendo reservar en el instante indicado. */
    public boolean estaVigente(LocalDateTime ahora) {
        if (ahora == null) {
            throw new IllegalArgumentException("La fecha de referencia es obligatoria.");
        }
        return activo && (fechaFin == null || fechaFin.isAfter(ahora));
    }

    /** Indica si el bloqueo está activo pero ya ha superado su fecha de fin. */
    public boolean estaVencido(LocalDateTime ahora) {
        if (ahora == null) {
            throw new IllegalArgumentException("La fecha de referencia es obligatoria.");
        }
        return activo && fechaFin != null && !fechaFin.isAfter(ahora);
    }

    /** Levanta el bloqueo marcándolo como inactivo y registrando el instante. */
    public void levantar(LocalDateTime ahora) {
        if (ahora == null) {
            throw new IllegalArgumentException("La fecha de levantamiento es obligatoria.");
        }
        this.activo = false;
        this.fechaLevantamiento = ahora;
    }

    public Long getId() {
        return id;
    }

    public long getIdCliente() {
        return idCliente;
    }

    public String getMotivo() {
        return motivo;
    }

    public LocalDateTime getFechaInicio() {
        return fechaInicio;
    }

    public LocalDateTime getFechaFin() {
        return fechaFin;
    }

    public boolean isActivo() {
        return activo;
    }

    public LocalDateTime getFechaLevantamiento() {
        return fechaLevantamiento;
    }
}
