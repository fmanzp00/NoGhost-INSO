package es.unileon.noghost.negocio;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Servicio del catálogo del local (corte, tinte, manicura...).
 *
 * <p>Fase 0: versión mínima para probar la cadena BD → core → app.
 * TODO: cuando exista la clase Dinero, usarla para el precio en lugar de BigDecimal,
 * y lanzar las excepciones de negocio del proyecto en lugar de IllegalArgumentException.
 *
 * @param id          identificador en la base de datos
 * @param nombre      nombre visible del servicio
 * @param descripcion descripción breve (RF-08); vacía si no tiene
 * @param duracionMin duración en minutos (mayor que 0)
 * @param precio      precio en euros (no negativo)
 * @param activo      si se ofrece actualmente
 */
public record Servicio(long id, String nombre, String descripcion, int duracionMin,
        BigDecimal precio, boolean activo) {

    public Servicio {
        Objects.requireNonNull(nombre, "El nombre del servicio es obligatorio");
        Objects.requireNonNull(precio, "El precio del servicio es obligatorio");
        if (nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del servicio no puede estar vacío");
        }
        if (duracionMin <= 0) {
            throw new IllegalArgumentException("La duración debe ser mayor que 0 minutos: " + duracionMin);
        }
        if (precio.signum() < 0) {
            throw new IllegalArgumentException("El precio no puede ser negativo: " + precio);
        }
        nombre = nombre.strip();
        descripcion = descripcion == null ? "" : descripcion.strip();
    }

    /** Servicio sin descripción. */
    public Servicio(long id, String nombre, int duracionMin, BigDecimal precio, boolean activo) {
        this(id, nombre, "", duracionMin, precio, activo);
    }

    /**
     * Copia de este servicio dada de baja ({@code activo = false}); el original no cambia.
     *
     * <p>El DCD la define como {@code void}; como el servicio es un record inmutable, devuelve
     * la copia desactivada.
     */
    public Servicio desactivar() {
        return new Servicio(id, nombre, descripcion, duracionMin, precio, false);
    }
}
