package es.unileon.noghost.negocio;

import es.unileon.noghost.comunes.ReglaNegocioException;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.IntPredicate;

/**
 * Catálogo de servicios del local (RF-08, CU-08): consulta, alta, modificación
 * y baja lógica con las reglas del negocio.
 *
 * <p>Trabaja en memoria; cargar y guardar los servicios es cosa de quien lo usa.
 */
public class CatalogoServicios {

    private static final int MAXIMO_NOMBRE = 100;
    private static final int MAXIMO_DESCRIPCION = 255;
    private static final int DECIMALES_PRECIO = 2;
    /** Mayor precio que admite la columna {@code DECIMAL(10,2)}. */
    private static final BigDecimal PRECIO_MAXIMO = new BigDecimal("99999999.99");
    /** Mayor duración que admite la columna {@code SMALLINT UNSIGNED}. */
    private static final int DURACION_MAXIMA = 65535;

    private final List<Servicio> servicios;

    private final IntPredicate esMultiploDelTramo;

    /** Catálogo con los servicios indicados (se copia la lista) que admite cualquier duración. */
    public CatalogoServicios(List<Servicio> servicios) {
        this(servicios, minutos -> true);
    }

    /**
     * Catálogo con los servicios indicados (se copia la lista).
     *
     * @param esMultiploDelTramo dice si una duración en minutos encaja en el tramo de la agenda
     */
    public CatalogoServicios(List<Servicio> servicios, IntPredicate esMultiploDelTramo) {
        this.servicios = new ArrayList<>(servicios);
        this.esMultiploDelTramo = Objects.requireNonNull(esMultiploDelTramo);
    }

    /** Todos los servicios, activos e inactivos, en el orden en que entraron. */
    public List<Servicio> getServicios() {
        return List.copyOf(servicios);
    }

    /** Solo los servicios que se ofrecen actualmente. */
    public List<Servicio> getActivos() {
        return servicios.stream().filter(Servicio::activo).toList();
    }

    /**
     * Servicio con ese identificador, si existe.
     *
     * <p>El diseño indica que devuelve {@code Servicio}; se usa {@code Optional} para que quien
     * llama no pueda olvidar el caso de que no exista.
     */
    public Optional<Servicio> buscar(long id) {
        return servicios.stream().filter(s -> s.id() == id).findFirst();
    }

    /**
     * Da de alta un servicio en el catálogo.
     *
     * @return el servicio nuevo, con identificador 0 hasta que se guarde
     * @throws ReglaNegocioException si los datos incumplen alguna regla; el mensaje es para el
     *         usuario
     */
    public Servicio crearServicio(String nombre, String descripcion, BigDecimal precio,
            int duracionMin, boolean activo) {
        Servicio nuevo = validar(0, nombre, descripcion, precio, duracionMin, activo);
        servicios.add(nuevo);
        return nuevo;
    }

    /**
     * Modifica un servicio del catálogo (CU-08, 3a).
     *
     * <p>El nuevo precio no es retroactivo: las citas guardan su {@code precioAplicado}
     * ({@code Cita}, de Erik).
     *
     * @return el servicio modificado, con el mismo identificador
     * @throws ReglaNegocioException si el servicio no existe o los datos incumplen alguna regla;
     *         el mensaje es para el usuario
     */
    public Servicio modificarServicio(long id, String nombre, String descripcion,
            BigDecimal precio, int duracionMin, boolean activo) {
        Servicio actual = existente(id);
        Servicio modificado = validar(id, nombre, descripcion, precio, duracionMin, activo);
        servicios.set(servicios.indexOf(actual), modificado);
        return modificado;
    }

    /**
     * Da de baja un servicio sin borrarlo (CU-08, 3b y 3c).
     *
     * @return el servicio ya inactivo
     * @throws ReglaNegocioException si el servicio no existe o ya está dado de baja
     */
    public Servicio desactivarServicio(long id) {
        Servicio actual = existente(id);
        if (!actual.activo()) {
            throw new ReglaNegocioException(
                    "El servicio «" + actual.nombre() + "» ya está dado de baja.");
        }
        Servicio inactivo = actual.desactivar();
        servicios.set(servicios.indexOf(actual), inactivo);
        return inactivo;
    }

    private Servicio existente(long id) {
        return buscar(id).orElseThrow(
                () -> new ReglaNegocioException("El servicio ya no existe en el catálogo."));
    }

    /** Comprueba las reglas comunes a alta y modificación y construye el servicio. */
    private Servicio validar(long id, String nombre, String descripcion, BigDecimal precio,
            int duracionMin, boolean activo) {
        String nombreLimpio = nombre == null ? "" : nombre.strip();
        String descripcionLimpia = descripcion == null ? "" : descripcion.strip();
        validarNombre(nombreLimpio, id);
        if (longitud(descripcionLimpia) > MAXIMO_DESCRIPCION) {
            throw new ReglaNegocioException("La descripción no puede tener más de "
                    + MAXIMO_DESCRIPCION + " caracteres.");
        }
        validarPrecio(precio);
        validarDuracion(duracionMin);

        // TODO(PT0.E): precio en Dinero.
        return new Servicio(id, nombreLimpio, descripcionLimpia, duracionMin,
                precio.setScale(DECIMALES_PRECIO), activo);
    }

    private void validarNombre(String nombre, long idPropio) {
        if (nombre.isEmpty()) {
            throw new ReglaNegocioException("El nombre del servicio es obligatorio.");
        }
        if (longitud(nombre) > MAXIMO_NOMBRE) {
            throw new ReglaNegocioException(
                    "El nombre no puede tener más de " + MAXIMO_NOMBRE + " caracteres.");
        }
        // Un alta llega con id 0: se compara con todos.
        if (servicios.stream().anyMatch(s -> (idPropio == 0 || s.id() != idPropio)
                && clave(s.nombre()).equals(clave(nombre)))) {
            throw new ReglaNegocioException("Ya existe un servicio llamado «" + nombre + "».");
        }
    }

    private static void validarPrecio(BigDecimal precio) {
        if (precio == null) {
            throw new ReglaNegocioException("El precio es obligatorio.");
        }
        if (precio.signum() <= 0) {
            throw new ReglaNegocioException("El precio debe ser mayor que 0.");
        }
        if (precio.stripTrailingZeros().scale() > DECIMALES_PRECIO) {
            throw new ReglaNegocioException("El precio admite como mucho dos decimales.");
        }
        if (precio.compareTo(PRECIO_MAXIMO) > 0) {
            throw new ReglaNegocioException("El precio es demasiado alto.");
        }
    }

    private void validarDuracion(int duracionMin) {
        if (duracionMin <= 0) {
            throw new ReglaNegocioException("La duración debe ser mayor que 0 minutos.");
        }
        if (duracionMin > DURACION_MAXIMA) {
            throw new ReglaNegocioException("La duración es demasiado larga.");
        }
        if (!esMultiploDelTramo.test(duracionMin)) {
            throw new ReglaNegocioException(
                    "La duración debe ser múltiplo del tramo de la agenda.");
        }
    }

    /** Caracteres tal como los cuenta la base de datos (un emoji cuenta como uno). */
    private static int longitud(String texto) {
        return texto.codePointCount(0, texto.length());
    }

    /**
     * Nombre comparable sin mayúsculas ni tildes, como la collation utf8mb4_unicode_ci de la BD:
     * así la regla de nombre único coincide con la restricción UNIQUE de la tabla.
     */
    private static String clave(String nombre) {
        return Normalizer.normalize(nombre.strip(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
