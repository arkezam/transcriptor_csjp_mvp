package pe.csjp.transcriptor.integration.almacen;

final class Rutas {

    private Rutas() {
    }

    /** Rechaza rutas que intenten salir de la raíz. */
    static String validar(String ruta) {
        if (ruta == null || ruta.isBlank() || ruta.startsWith("/") || ruta.contains("\\")
                || ruta.contains("..") || ruta.contains("//")) {
            throw new IllegalArgumentException("Ruta de almacenamiento no válida: " + ruta);
        }
        return ruta;
    }
}
