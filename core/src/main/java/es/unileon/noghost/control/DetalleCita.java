package es.unileon.noghost.control;

import es.unileon.noghost.antighosting.Penalizacion;
import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.Porcentaje;
import es.unileon.noghost.reservas.Cita;
import java.util.Objects;
import java.util.Optional;

/**
 * Información completa de una cita para la vista de detalle y el diálogo previo a cancelar (CU-04).
 *
 * @param cita                    la cita consultada
 * @param penalizacion            penalización ya registrada sobre la cita, si existe
 * @param porcentajeSiCancela     porcentaje de recargo si se cancela en el instante actual (0 % o 50 %)
 * @param costeSiCancela          importe estimado si se cancela en el instante actual
 */
public record DetalleCita(
        Cita cita,
        Optional<Penalizacion> penalizacion,
        Porcentaje porcentajeSiCancela,
        Dinero costeSiCancela) {

    public DetalleCita {
        Objects.requireNonNull(cita, "cita");
        Objects.requireNonNull(penalizacion, "penalizacion");
        Objects.requireNonNull(porcentajeSiCancela, "porcentajeSiCancela");
        Objects.requireNonNull(costeSiCancela, "costeSiCancela");
    }
}
