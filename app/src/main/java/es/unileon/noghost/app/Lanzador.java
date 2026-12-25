package es.unileon.noghost.app;

/**
 * Lanza {@link NoGhostApp} desde el IDE (botón «Run» de VS Code, IntelliJ...).
 *
 * <p>Una clase que no hereda de Application evita el error «JavaFX runtime components are
 * missing» cuando JavaFX está en el classpath en vez de en el module path.
 */
public final class Lanzador {

    private Lanzador() {
    }

    public static void main(String[] args) {
        NoGhostApp.main(args);
    }
}
