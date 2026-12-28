package es.unileon.noghost.antighosting;

import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.Porcentaje;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Penalización económica derivada de una cancelación tardía (RF-04) o una inasistencia (RF-02),
 * expresada en {@link Dinero} y compatible con los contratos de {@code pagos} (DCD Fig. 11).
 */
public final class Penalizacion {

    private long id;
    private final long idCita;
    private final long idCliente;
    private final TipoPenalizacion tipo;
    private final Porcentaje porcentaje;
    private final Dinero importeDinero;
    private EstadoPenalizacion estado;
    private final LocalDateTime fechaCreacion;
    private final String motivo;

    /** Constructor compatible con el contrato inicial de cobros. */
    public Penalizacion(long id, long idCita, long idCliente, BigDecimal importe) {
        this(
                id,
                idCita,
                idCliente,
                TipoPenalizacion.CANCELACION_TARDIA,
                Porcentaje.de(50),
                validarImportePositivo(importe),
                EstadoPenalizacion.PENDIENTE,
                LocalDateTime.now(),
                null);
    }

    /** Constructor completo utilizado por {@link PoliticaAntiGhosting} y la persistencia. */
    public Penalizacion(
            long id,
            long idCita,
            long idCliente,
            TipoPenalizacion tipo,
            Porcentaje porcentaje,
            Dinero importeDinero,
            EstadoPenalizacion estado,
            LocalDateTime fechaCreacion,
            String motivo) {
        if (importeDinero == null || !importeDinero.esPositivo()) {
            throw new IllegalArgumentException("El importe de la penalización debe ser mayor que cero.");
        }
        this.id = id;
        this.idCita = idCita;
        this.idCliente = idCliente;
        this.tipo = Objects.requireNonNull(tipo, "tipo");
        this.porcentaje = Objects.requireNonNull(porcentaje, "porcentaje");
        this.importeDinero = importeDinero;
        this.estado = Objects.requireNonNull(estado, "estado");
        this.fechaCreacion = Objects.requireNonNull(fechaCreacion, "fechaCreacion");
        this.motivo = (motivo == null || motivo.isBlank()) ? null : motivo.strip();
    }

    private static Dinero validarImportePositivo(BigDecimal importe) {
        if (importe == null || importe.signum() <= 0) {
            throw new IllegalArgumentException("El importe de la penalización debe ser mayor que cero.");
        }
        return Dinero.euros(importe);
    }

    /** Asigna el identificador generado al insertar en base de datos. */
    public void asignarId(long nuevoId) {
        if (this.id > 0) {
            throw new IllegalStateException("La penalización ya tiene asignado el id " + this.id + ".");
        }
        this.id = nuevoId;
    }

    public long getId() {
        return id;
    }

    public long getIdCita() {
        return idCita;
    }

    public long getIdCliente() {
        return idCliente;
    }

    public TipoPenalizacion getTipo() {
        return tipo;
    }

    public Porcentaje getPorcentaje() {
        return porcentaje;
    }

    /** Importe monetario en euros (compatible con el contrato de pagos). */
    public BigDecimal getImporte() {
        return importeDinero.cantidad();
    }

    public Dinero getImporteDinero() {
        return importeDinero;
    }

    public EstadoPenalizacion getEstado() {
        return estado;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }

    public String getMotivo() {
        return motivo;
    }

    public void marcarCargada() {
        estado = EstadoPenalizacion.CARGADA;
    }

    public void marcarPendiente() {
        estado = EstadoPenalizacion.PENDIENTE;
    }

    public void marcarPagada() {
        estado = EstadoPenalizacion.PAGADA;
    }

    /** Anula la deuda pendiente cuando se perdona por causa mayor (RF-32). */
    public void anular() {
        estado = EstadoPenalizacion.ANULADA;
    }

    /** Indica si ya se cobró, con tarjeta o en el local. */
    public boolean estaCobrada() {
        return estado == EstadoPenalizacion.CARGADA || estado == EstadoPenalizacion.PAGADA;
    }

    /** Indica si sigue generando deuda pendiente para el cliente. */
    public boolean estaPendiente() {
        return estado == EstadoPenalizacion.PENDIENTE;
    }
}
