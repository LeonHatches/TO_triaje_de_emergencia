package interfaz;

import java.awt.Color;
import java.awt.FlowLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;

final class IndicadorTriaje {
    private static final Nivel[] NIVELES = {
            new Nivel("Resucitación", "#DC2626", "#FFF1F2", "#B42318", "#FECACA"),
            new Nivel("Emergencia", "#EA580C", "#FFF4EB", "#B6430C", "#FED7AA"),
            new Nivel("Urgencia", "#D99A06", "#FFF9E7", "#855400", "#FCE3A0"),
            new Nivel("Urgencia menor", "#16A34A", "#EFFAF3", "#17723C", "#C5EACF"),
            new Nivel("No urgente", "#2563EB", "#EFF4FF", "#1F4ABE", "#CEDDFF")
    };

    private record Nivel(String etiqueta, String color, String fondo, String texto, String borde) {}

    private IndicadorTriaje() {}

    static Color color(int nivel) {
        return Color.decode(NIVELES[nivel - 1].color());
    }

    static String nombre(int nivel) {
        return NIVELES[nivel - 1].etiqueta();
    }

    static JLabel nivel(int numero, boolean abreviado) {
        Nivel nivel = NIVELES[numero - 1];
        String etiqueta = "T" + numero + (abreviado ? "" : " " + nivel.etiqueta());
        JLabel distintivo = TemaVisual.insignia(etiqueta, Color.decode(nivel.texto()),
                Color.decode(nivel.fondo()), Color.decode(nivel.borde()));
        distintivo.setIcon(new Punto(color(numero)));
        distintivo.setIconTextGap(5);
        distintivo.setToolTipText("T" + numero + " · " + nivel.etiqueta());
        return distintivo;
    }

    static JLabel prioridad(int prioridad) {
        return TemaVisual.insignia("P" + prioridad, TemaVisual.SECUNDARIO, TemaVisual.LIENZO, TemaVisual.BORDE);
    }

    static JPanel clasificacion(int triaje, int prioridad) {
        JPanel fila = TemaVisual.transparente(new FlowLayout(FlowLayout.LEFT, 6, 0));
        fila.add(nivel(triaje, false));
        fila.add(prioridad(prioridad));
        return fila;
    }

    private record Punto(Color color) implements javax.swing.Icon {
        @Override public int getIconWidth() { return 6; }
        @Override public int getIconHeight() { return 6; }

        @Override
        public void paintIcon(java.awt.Component componente, java.awt.Graphics g, int x, int y) {
            g.setColor(color);
            g.fillRoundRect(x, y, 6, 6, 3, 3);
        }
    }
}
