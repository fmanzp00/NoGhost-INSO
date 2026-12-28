package es.unileon.noghost.antighosting;

/** Situación de cobro de una penalización Anti-Ghosting. */
public enum EstadoPenalizacion {
    PENDIENTE("Pendiente de pago"),
    CARGADA("Cargada en tarjeta"),
    PAGADA("Pagada en local"),
    ANULADA("Anulada por causa mayor");

    private final String descripcion;

    EstadoPenalizacion(String descripcion) {
        this.descripcion = descripcion;
    }

    public String getDescripcion() {
        return descripcion;
    }
}
