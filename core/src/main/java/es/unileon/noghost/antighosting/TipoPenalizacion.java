package es.unileon.noghost.antighosting;

/** Motivo por el que se genera una penalización Anti-Ghosting (RF-04 y RF-02). */
public enum TipoPenalizacion {
    CANCELACION_TARDIA("Cancelación tardía (< 24 h)"),
    INASISTENCIA("Inasistencia (no presentado)");

    private final String descripcion;

    TipoPenalizacion(String descripcion) {
        this.descripcion = descripcion;
    }

    public String getDescripcion() {
        return descripcion;
    }
}
