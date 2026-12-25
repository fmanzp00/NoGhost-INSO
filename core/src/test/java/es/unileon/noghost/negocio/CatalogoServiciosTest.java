package es.unileon.noghost.negocio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.ReglaNegocioException;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class CatalogoServiciosTest {

    private static final Servicio CORTE =
            new Servicio(1, "Corte de pelo", 30, new BigDecimal("15.00"), true);
    private static final Servicio CEJAS =
            new Servicio(2, "Cejas", 15, new BigDecimal("8.50"), false);

    private final CatalogoServicios catalogo = new CatalogoServicios(List.of(CORTE, CEJAS));

    @Test
    void altaCorrecta() {
        Servicio nuevo = catalogo.crearServicio(
                " Manicura ", null, new BigDecimal("12.5"), 45, true);

        assertEquals(new Servicio(0, "Manicura", "", 45, new BigDecimal("12.50"), true), nuevo);
        assertEquals(List.of(CORTE, CEJAS, nuevo), catalogo.getServicios());
    }

    @Test
    void nombreDuplicadoSinDistinguirMayusculas() {
        ReglaNegocioException error = rechaza("  CORTE DE PELO ", BigDecimal.TEN, 30);

        assertEquals("Ya existe un servicio llamado «CORTE DE PELO».", error.getMessage());
    }

    @Test
    void nombreDuplicadoSinDistinguirTildes() {
        ReglaNegocioException error = rechaza("Córte de pélo", BigDecimal.TEN, 30);

        assertEquals("Ya existe un servicio llamado «Córte de pélo».", error.getMessage());
    }

    @Test
    void nombreVacio() {
        assertEquals("El nombre del servicio es obligatorio.",
                rechaza("   ", BigDecimal.TEN, 30).getMessage());
    }

    @Test
    void precioNegativo() {
        assertEquals("El precio no puede ser negativo.",
                rechaza("Tinte", new BigDecimal("-1"), 30).getMessage());
    }

    @Test
    void precioConTresDecimales() {
        assertEquals("El precio admite como mucho dos decimales.",
                rechaza("Tinte", new BigDecimal("1.005"), 30).getMessage());
    }

    @Test
    void duracionCero() {
        assertEquals("La duración debe ser mayor que 0 minutos.",
                rechaza("Tinte", BigDecimal.TEN, 0).getMessage());
    }

    @Test
    void textosDemasiadoLargos() {
        rechaza("a".repeat(101), BigDecimal.TEN, 30);
        assertThrows(ReglaNegocioException.class, () -> catalogo.crearServicio(
                "Tinte", "a".repeat(256), BigDecimal.TEN, 30, true));
    }

    @Test
    void valoresQueNoCabenEnLaBaseDeDatos() {
        rechaza("Tinte", new BigDecimal("100000000"), 30);
        rechaza("Tinte", BigDecimal.TEN, 65536);
    }

    @Test
    void getActivosExcluyeInactivos() {
        assertEquals(List.of(CORTE), catalogo.getActivos());
    }

    @Test
    void buscarPorId() {
        assertEquals(CEJAS, catalogo.buscar(2).orElseThrow());
        assertTrue(catalogo.buscar(99).isEmpty());
    }

    private ReglaNegocioException rechaza(String nombre, BigDecimal precio, int duracionMin) {
        ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
                () -> catalogo.crearServicio(nombre, "", precio, duracionMin, true));
        assertEquals(List.of(CORTE, CEJAS), catalogo.getServicios());
        return error;
    }
}
