package interfaz;

import java.awt.*;
import javax.swing.*;
import static interfaz.TemaVisual.*;

final class AvisoEnLinea extends JPanel {
    enum Tipo { ERROR, ADVERTENCIA, INFORMACION }

    AvisoEnLinea(Tipo tipo, String mensaje, JButton accion) {
        super(new BorderLayout(9, 0));
        setOpaque(false);
        Color frente = switch (tipo) {
            case ERROR -> TEXTO_ERROR;
            case ADVERTENCIA -> AVISO;
            case INFORMACION -> INFO;
        };
        Color fondo = switch (tipo) {
            case ERROR -> ERROR_FONDO;
            case ADVERTENCIA -> AVISO_FONDO;
            case INFORMACION -> INFO_FONDO;
        };
        Color borde = switch (tipo) {
            case ERROR -> ERROR_BORDE;
            case ADVERTENCIA -> AVISO_BORDE;
            case INFORMACION -> INFO_BORDE;
        };
        String icono = switch (tipo) {
            case ERROR -> "circle-alert";
            case ADVERTENCIA -> "triangle-alert";
            case INFORMACION -> "info";
        };

        JPanel superficie = redondeado(new BorderLayout(9, 0), fondo, borde, 9);
        superficie.setBorder(margen(7, 11, 6, 9));
        JLabel simbolo = new JLabel(Iconos.obtener(icono, 16, frente));
        simbolo.setVerticalAlignment(SwingConstants.TOP);
        superficie.add(simbolo, BorderLayout.WEST);
        JTextArea texto = textoLargo(mensaje, 12, frente);
        texto.setRows(mensaje.length() < 90 ? 1 : 2);
        superficie.add(texto, BorderLayout.CENTER);
        if (accion != null) superficie.add(accion, BorderLayout.EAST);
        add(superficie);
    }
}
