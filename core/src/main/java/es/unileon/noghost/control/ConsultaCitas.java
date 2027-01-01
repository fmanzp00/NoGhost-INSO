package es.unileon.noghost.control;

import java.time.LocalDate;
import java.util.List;

/**
 * Consulta de las citas de un periodo. Es la firma que se propone para CitaDAO en la reunión de
 * contratos.
 */
@FunctionalInterface
public interface ConsultaCitas {

    /**
     * Citas que empiezan entre las dos fechas, ambas incluidas, en orden cronológico.
     *
     * @throws es.unileon.noghost.comunes.PersistenciaException si falla la consulta
     */
    List<CitaAgenda> citasEntre(LocalDate desde, LocalDate hasta);
}
