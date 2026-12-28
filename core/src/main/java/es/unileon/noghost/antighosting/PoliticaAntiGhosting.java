package es.unileon.noghost.antighosting;

import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.Porcentaje;
import es.unileon.noghost.reservas.Cita;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

/**
 * Reglas económicas del sistema Anti-Ghosting (RF-04 y RF-02, DCD Fig. 11):
 * cancelar con 24 h o más de antelación es gratuito (0 %), con menos de 24 h conlleva un 50 %
 * y no presentarse a la cita conlleva un 75 %.
 */
public class PoliticaAntiGhosting {

    public static final long HORAS_ANTELACION_SIN_CARGO = 24L;
    public static final Porcentaje PORCENTAJE_CANCELACION_TARDIA = Porcentaje.de(50);
    public static final Porcentaje PORCENTAJE_INASISTENCIA = Porcentaje.de(75);

    private final Clock reloj;

    public PoliticaAntiGhosting() {
        this(Clock.systemDefaultZone());
    }

    public PoliticaAntiGhosting(Clock reloj) {
        this.reloj = Objects.requireNonNull(reloj, "reloj");
    }

    /** Porcentaje que se aplicaría si la cita se cancelara en el instante actual. */
    public Porcentaje porcentajeCancelacion(Cita cita) {
        Objects.requireNonNull(cita, "cita");
        long horasRestantes = cita.horasHastaInicio(reloj);
        return horasRestantes >= HORAS_ANTELACION_SIN_CARGO
                ? Porcentaje.CERO
                : PORCENTAJE_CANCELACION_TARDIA;
    }

    /** Importe estimado de penalización si la cita se cancelara en el instante actual. */
    public Dinero estimarCosteCancelacion(Cita cita) {
        Porcentaje porcentaje = porcentajeCancelacion(cita);
        return cita.getPrecioAplicado().por(porcentaje);
    }

    /**
     * Calcula la penalización correspondiente a una cancelación del cliente (RF-04).
     *
     * @return penalización del 50 % si faltan menos de 24 h y el importe resulta positivo; vacío si es 0 %
     */
    public Optional<Penalizacion> calcularCancelacion(Cita cita, String motivo) {
        Objects.requireNonNull(cita, "cita");
        Porcentaje porcentaje = porcentajeCancelacion(cita);
        Dinero importe = cita.getPrecioAplicado().por(porcentaje);
        if (!importe.esPositivo()) {
            return Optional.empty();
        }
        long idCita = cita.getId() == null ? 0L : cita.getId();
        long idCliente = cita.getCliente().getId() == null ? 0L : cita.getCliente().getId();
        return Optional.of(new Penalizacion(
                0L,
                idCita,
                idCliente,
                TipoPenalizacion.CANCELACION_TARDIA,
                porcentaje,
                importe,
                EstadoPenalizacion.PENDIENTE,
                LocalDateTime.now(reloj),
                motivo));
    }

    /**
     * Calcula la penalización del 75 % por inasistencia del cliente (RF-02).
     *
     * @return penalización del 75 % si el importe resulta positivo; vacío si el servicio tenía coste 0
     */
    public Optional<Penalizacion> calcularInasistencia(Cita cita, String motivo) {
        Objects.requireNonNull(cita, "cita");
        Dinero importe = cita.getPrecioAplicado().por(PORCENTAJE_INASISTENCIA);
        if (!importe.esPositivo()) {
            return Optional.empty();
        }
        long idCita = cita.getId() == null ? 0L : cita.getId();
        long idCliente = cita.getCliente().getId() == null ? 0L : cita.getCliente().getId();
        return Optional.of(new Penalizacion(
                0L,
                idCita,
                idCliente,
                TipoPenalizacion.INASISTENCIA,
                PORCENTAJE_INASISTENCIA,
                importe,
                EstadoPenalizacion.PENDIENTE,
                LocalDateTime.now(reloj),
                motivo));
    }
}
