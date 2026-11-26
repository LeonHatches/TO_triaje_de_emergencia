package interfaz;

import javax.swing.JLabel;
import javax.swing.JTextField;

final class CampoDni extends JTextField {
    private final JLabel contador = TemaVisual.texto("0/8", 11, TemaVisual.AYUDA);

    CampoDni() {
        super(16);
        setToolTipText("DNI de ocho dígitos");
        getAccessibleContext().setAccessibleName("DNI");
        putClientProperty("JTextField.placeholderText", "DNI · 8 dígitos");
        putClientProperty("JTextField.leadingIcon", Iconos.obtener("contact-round", 16, TemaVisual.AYUDA));
        instalarContador();
        TemaVisual.escuchar(this, () -> {
            int longitud = getText().strip().length();
            contador.setText(longitud + "/8");
            contador.setForeground(longitud == 8 ? TemaVisual.MARCA : TemaVisual.AYUDA);
            putClientProperty("JComponent.outline", null);
        });
    }

    void bloquear(boolean bloqueado) {
        setEditable(!bloqueado);
        setBackground(bloqueado ? TemaVisual.LECTURA : TemaVisual.SUPERFICIE);
        if (bloqueado) {
            putClientProperty("JTextField.trailingComponent", null);
            putClientProperty("JTextField.trailingIcon", Iconos.obtener("lock-keyhole", 15, TemaVisual.AYUDA));
        } else {
            putClientProperty("JTextField.trailingIcon", null);
            instalarContador();
        }
    }

    private void instalarContador() {
        contador.setBorder(TemaVisual.margen(0, 5, 0, 8));
        putClientProperty("JTextField.trailingComponent", contador);
    }
}
