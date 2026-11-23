package interfaz;

public final class IdentidadVisual {
    public static final String NOMBRE = "Triaje de Emergencias";
    public static final String ESTABLECIMIENTO =
            System.getProperty("triaje.establecimiento", "Hospital Mariano Melgar");

    private IdentidadVisual() {}
}
