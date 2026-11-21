package interfaz;

import java.awt.Component;
import javax.swing.JOptionPane;

public final class Dialogos {
    private Dialogos() {
    }

    public static void informar(Component padre, String mensaje) {
        JOptionPane.showMessageDialog(padre, mensaje, "Información", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void advertir(Component padre, String mensaje) {
        JOptionPane.showMessageDialog(padre, mensaje, "Aviso", JOptionPane.WARNING_MESSAGE);
    }

    public static boolean confirmarAlta(Component padre) {
        return JOptionPane.showConfirmDialog(padre, "Paciente no encontrado. ¿Deseas registrarlo?",
                "Confirmar", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }
}
