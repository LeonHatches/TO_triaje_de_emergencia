package interfaz;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import objetos.Paciente.TipoDocumento;
import javax.swing.JTextField;

final class CampoDni extends JTextField {
    private final JComboBox<TipoDocumento> tipos = new JComboBox<>(TipoDocumento.values());
    private final JLabel contador = TemaVisual.texto("0/8", 11, TemaVisual.AYUDA);

    CampoDni() {
        super(16);
        getAccessibleContext().setAccessibleName("Número de documento");
        tipos.getAccessibleContext().setAccessibleName("Tipo de documento");
        tipos.addActionListener(e -> actualizarFormato());
        actualizarFormato();
        putClientProperty("JTextField.leadingIcon", Iconos.obtener("contact-round", 16, TemaVisual.AYUDA));
        instalarContador();
        TemaVisual.escuchar(this, () -> {
            actualizarContador();
            putClientProperty("JComponent.outline", null);
        });
    }

    JComboBox<TipoDocumento> selectorTipo() { return tipos; }

    TipoDocumento tipo() { return (TipoDocumento) tipos.getSelectedItem(); }

    private void actualizarFormato() {
        setToolTipText(tipo() + ": " + tipo().formato());
        putClientProperty("JTextField.placeholderText", tipo() + " · " + tipo().formato());
        actualizarContador();
    }

    private void actualizarContador() {
        int longitud = getText().strip().length();
        int maximo = tipo().maximo();
        contador.setText(longitud + "/" + maximo);
        contador.setForeground(longitud == maximo ? TemaVisual.MARCA : TemaVisual.AYUDA);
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
