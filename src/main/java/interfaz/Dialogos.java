package interfaz;

import java.awt.*;
import java.awt.event.KeyEvent;
import javax.swing.*;
import objetos.PacienteTriaje;
import objetos.Paciente.Documento;
import static interfaz.TemaVisual.*;

public final class Dialogos {
    private enum Tipo { INFO, CONFIRMACION, AVISO, ERROR }

    private Dialogos() {}

    public static void informar(Component padre, String mensaje) {
        mostrar(padre, Tipo.INFO, "Información", mensaje, "Entendido", null);
    }

    public static void advertir(Component padre, String mensaje) {
        mostrar(padre, Tipo.AVISO, "Aviso", mensaje, "Entendido", null);
    }

    public static void error(Component padre, String titulo, String mensaje) {
        mostrar(padre, Tipo.ERROR, titulo, mensaje, "Entendido", null);
    }

    public static boolean confirmarAlta(Component padre, Documento documento) {
        return mostrar(padre, Tipo.CONFIRMACION, "Paciente no registrado",
                "No existe un paciente con " + documento + ". ¿Deseas registrarlo?", "Registrar paciente", "Cancelar");
    }

    public static boolean confirmarCambio(Component padre, PacienteTriaje nuevo) {
        var paciente = nuevo.paciente();
        return mostrar(padre, Tipo.AVISO, "La primera posición de la cola cambió",
                "Ahora el primero es " + paciente.getNombre() + " " + paciente.getApellidos() + " (T" + nuevo.triaje()
                        + ", " + nuevo.motivo().descripcion() + "). ¿Deseas atenderlo?", "Atender", "Revisar cola");
    }

    private static boolean mostrar(Component padre, Tipo tipo, String titulo, String mensaje,
                                   String aceptar, String cancelar) {
        Window padreVentana = padre instanceof Window ventana ? ventana
                : padre == null ? null : SwingUtilities.getWindowAncestor(padre);
        var modal = new JDialog(padreVentana, titulo, Dialog.ModalityType.APPLICATION_MODAL);
        modal.setUndecorated(true);
        modal.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        if (modal.getGraphicsConfiguration().getDevice().isWindowTranslucencySupported(
                GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT)) {
            modal.setBackground(new Color(0, 0, 0, 0));
        }
        JPanel tarjeta = superficie(new BorderLayout());

        String icono = switch (tipo) {
            case CONFIRMACION -> "user-round-plus";
            case AVISO -> "triangle-alert";
            case ERROR -> "circle-alert";
            case INFO -> "check";
        };
        Color color = switch (tipo) {
            case CONFIRMACION, INFO -> MARCA;
            case AVISO -> AVISO;
            case ERROR -> TEXTO_ERROR;
        };
        Color fondo = switch (tipo) {
            case CONFIRMACION, INFO -> SELECCION;
            case AVISO -> AVISO_FONDO;
            case ERROR -> ERROR_FONDO;
        };

        JPanel cuerpo = transparente(new BorderLayout(14, 0));
        cuerpo.setBorder(margen(20, 20, 12, 20));
        JPanel iconoPanel = redondeado(new BorderLayout(), fondo, null, 9);
        var simbolo = new JLabel(Iconos.obtener(icono, 19, color), SwingConstants.CENTER);
        simbolo.setBorder(margen(9, 9, 9, 9));
        iconoPanel.add(simbolo);
        JPanel ancla = transparente(new BorderLayout());
        ancla.add(iconoPanel, BorderLayout.NORTH);
        cuerpo.add(ancla, BorderLayout.WEST);

        JPanel textos = columna(null);
        textos.add(TemaVisual.titulo(titulo, 15, PETROLEO));
        textos.add(Box.createVerticalStrut(7));
        JTextArea detalle = textoLargo(mensaje, 13, SECUNDARIO);
        detalle.setLineWrap(true);
        detalle.setWrapStyleWord(true);
        detalle.setSize(320, Short.MAX_VALUE);
        detalle.setPreferredSize(new Dimension(320, detalle.getPreferredSize().height));
        detalle.setAlignmentX(Component.LEFT_ALIGNMENT);
        textos.add(detalle);
        cuerpo.add(textos, BorderLayout.CENTER);
        tarjeta.add(cuerpo);

        JPanel acciones = panel(new FlowLayout(FlowLayout.RIGHT, 8, 0), LIENZO);
        acciones.setBorder(BorderFactory.createCompoundBorder(linea(1, 0, 0, 0), margen(11, 13, 11, 13)));
        if (cancelar != null) {
            JButton volver = boton(cancelar, null, false);
            volver.addActionListener(e -> modal.dispose());
            acciones.add(volver);
        }
        boolean[] confirmado = {false};
        JButton principal = boton(aceptar, null, true);
        principal.addActionListener(e -> {
            confirmado[0] = true;
            modal.dispose();
        });
        acciones.add(principal);
        tarjeta.add(acciones, BorderLayout.SOUTH);
        modal.setContentPane(tarjeta);
        modal.getRootPane().setDefaultButton(principal);
        modal.getRootPane().registerKeyboardAction(e -> modal.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);

        RootPaneContainer propietario = padreVentana instanceof RootPaneContainer root ? root : null;
        Component vidrioAnterior = propietario == null ? null : propietario.getGlassPane();
        boolean vidrioVisible = vidrioAnterior != null && vidrioAnterior.isVisible();
        if (propietario != null) {
            JPanel sombra = new JPanel() {
                { setOpaque(false); }
                @Override protected void paintComponent(Graphics g) {
                    g.setColor(new Color(20, 44, 59, 96));
                    g.fillRect(0, 0, getWidth(), getHeight());
                }
            };
            propietario.setGlassPane(sombra);
            sombra.setVisible(true);
        }
        try {
            modal.pack();
            modal.setLocationRelativeTo(padreVentana);
            modal.setVisible(true);
        } finally {
            if (propietario != null) {
                propietario.setGlassPane(vidrioAnterior);
                vidrioAnterior.setVisible(vidrioVisible);
            }
        }
        return confirmado[0];
    }
}
