package interfaz;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import java.awt.Color;
import java.util.HashMap;
import java.util.Map;
import javax.swing.Icon;

final class Iconos {
    private record Clave(String nombre, int tamaño, Color color) {}
    private static final Map<Clave, Icon> ICONOS = new HashMap<>();

    private Iconos() {}

    static Icon obtener(String nombre, int tamaño, Color color) {
        return ICONOS.computeIfAbsent(new Clave(nombre, tamaño, color), clave -> {
            var icono = new FlatSVGIcon("interfaz/iconos/" + clave.nombre() + ".svg", clave.tamaño(), clave.tamaño());
            icono.setColorFilter(new FlatSVGIcon.ColorFilter(original -> clave.color()));
            return icono;
        });
    }
}
