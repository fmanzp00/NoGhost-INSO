package es.unileon.noghost.mensajeria;

import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.reservas.TipoEvento;
import es.unileon.noghost.usuarios.Cliente;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Aviso de que el local ha cancelado, cambiado de hora o modificado una cita del cliente
 * (RF-22). El texto lleva los datos de la cita, ya cambiados, y el motivo si lo hay.
 */
public class AvisoCambioCita extends Notificacion {

    public static final String TIPO = "CAMBIO_CITA";

    /** Los cambios de los que se avisa. */
    public static final Set<TipoEvento> CAMBIOS =
            EnumSet.of(TipoEvento.CANCELADA, TipoEvento.MOVIDA, TipoEvento.MODIFICADA);

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final Cita cita;
    private final TipoEvento tipoCambio;
    private final String motivo;

    /**
     * @param cita       la cita tal como ha quedado después del cambio
     * @param tipoCambio CANCELADA, MOVIDA o MODIFICADA
     * @param motivo     por qué lo ha hecho el local ({@code null} si no lo dijo)
     */
    public AvisoCambioCita(Cliente destinatario, LocalDateTime fechaHora, Cita cita,
            TipoEvento tipoCambio, String motivo) {
        super(destinatario, fechaHora);
        this.cita = Objects.requireNonNull(cita, "cita");
        this.tipoCambio = Objects.requireNonNull(tipoCambio, "tipoCambio");
        if (!CAMBIOS.contains(tipoCambio)) {
            throw new IllegalArgumentException("No es un cambio de cita: " + tipoCambio);
        }
        this.motivo = motivo == null || motivo.isBlank() ? null : motivo.strip();
    }

    @Override
    public String componerTexto() {
        String servicio = cita.getServicio().nombre();
        String dia = cita.getFranja().inicio().format(DIA);
        String hora = cita.getFranja().inicio().format(HORA);
        String texto = switch (tipoCambio) {
            case CANCELADA -> "El local ha cancelado tu cita de " + servicio + " del " + dia
                    + " a las " + hora + " (" + cita.getCodigo() + "). No se te cobrará nada.";
            case MOVIDA -> "El local ha cambiado la hora de tu cita de " + servicio + " ("
                    + cita.getCodigo() + "). Ahora es el " + dia + " a las " + hora + " con "
                    + cita.getProfesional().getNombre() + ".";
            default -> "El local ha modificado tu cita de " + servicio + " del " + dia
                    + " a las " + hora + " (" + cita.getCodigo()
                    + "). Mira los detalles en «Mis citas».";
        };
        return motivo == null ? texto : texto + " Motivo: " + motivo;
    }

    @Override
    public String getTipo() {
        return TIPO;
    }

    public Cita getCita() {
        return cita;
    }

    public TipoEvento getTipoCambio() {
        return tipoCambio;
    }

    public String getMotivo() {
        return motivo;
    }
}
