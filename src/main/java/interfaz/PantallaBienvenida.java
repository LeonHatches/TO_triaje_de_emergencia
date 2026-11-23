package interfaz;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.swing.*;
import static interfaz.TemaVisual.*;

public final class PantallaBienvenida extends JFrame {
    public PantallaBienvenida(Runnable comenzar) {
        super(IdentidadVisual.NOMBRE);
        setSize(1150, 710);
        setMinimumSize(new Dimension(820, 535));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JPanel exterior = panel(new BorderLayout(), Color.decode("#DCE3E9"));
        exterior.setBorder(margen(42, 55, 42, 55));
        JPanel escena = redondeado(new GridBagLayout(), PETROLEO, null, 18);
        var c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;

        JButton ingresar = boton("Ingresar", "arrow-right", true);
        ingresar.setHorizontalTextPosition(SwingConstants.LEADING);
        ingresar.addActionListener(evento -> {
            comenzar.run();
            dispose();
        });
        getRootPane().setDefaultButton(ingresar);

        JPanel izquierda = panel(new BorderLayout(), PETROLEO);
        izquierda.setBorder(margen(31, 45, 32, 38));
        izquierda.setPreferredSize(new Dimension(430, 420));
        BufferedImage escudo = cargar("identidad/minsa.png");
        if (escudo != null) {
            JLabel imagen = new JLabel(new ImageIcon(escudo.getScaledInstance(148, -1, Image.SCALE_SMOOTH)));
            imagen.getAccessibleContext().setAccessibleName("Perú · Ministerio de Salud");
            JPanel placa = redondeado(new BorderLayout(), SUPERFICIE, BORDE, 7);
            placa.setBorder(margen(5, 6, 5, 6));
            placa.add(imagen);
            JPanel identidad = transparente(new FlowLayout(FlowLayout.LEFT, 0, 0));
            identidad.add(placa);
            izquierda.add(identidad, BorderLayout.NORTH);
        }

        JPanel mensaje = columna(null);
        mensaje.add(destacado("Bienvenido", 14, MARCA_CLARA));
        mensaje.add(Box.createVerticalStrut(8));
        JTextArea encabezado = textoLargo(IdentidadVisual.NOMBRE, 31, Color.WHITE);
        encabezado.setFont(titulo("", 31, Color.WHITE).getFont());
        encabezado.setRows(1);
        mensaje.add(encabezado);
        mensaje.add(Box.createVerticalStrut(3));
        JTextArea establecimiento = textoLargo("“" + IdentidadVisual.ESTABLECIMIENTO + "”", 21, Color.WHITE);
        establecimiento.setFont(destacado("", 21, Color.WHITE).getFont());
        establecimiento.setRows(1);
        mensaje.add(establecimiento);
        mensaje.add(Box.createVerticalStrut(18));
        JTextArea introduccion = textoLargo("Registra pacientes, prioriza su atención por nivel de triaje y gestiona la cola de espera.",
                14, Color.decode("#B4C4D0"));
        introduccion.setRows(2);
        introduccion.setAlignmentX(LEFT_ALIGNMENT);
        mensaje.add(introduccion);
        mensaje.add(Box.createVerticalStrut(15));
        JPanel acciones = transparente(new FlowLayout(FlowLayout.LEFT, 0, 0));
        acciones.setAlignmentX(LEFT_ALIGNMENT);
        acciones.add(ingresar);
        acciones.add(Box.createHorizontalStrut(16));
        acciones.add(texto("o pulsa ", 12, Color.decode("#B4C4D0")));
        acciones.add(insignia("Enter", PETROLEO, SUPERFICIE, BORDE));
        mensaje.add(acciones);
        izquierda.add(mensaje, BorderLayout.SOUTH);

        c.gridx = 0;
        c.weightx = .46;
        escena.add(izquierda, c);
        c.gridx = 1;
        c.weightx = .54;
        escena.add(new Fotografia(), c);
        exterior.add(escena, BorderLayout.CENTER);
        setContentPane(exterior);
        exterior.addComponentListener(new ComponentAdapter() {
            private boolean compacto;

            @Override
            public void componentResized(ComponentEvent e) {
                boolean reducir = exterior.getWidth() < 970;
                if (compacto == reducir) return;
                compacto = reducir;
                exterior.setBorder(reducir ? margen(24, 27, 24, 27) : margen(42, 55, 42, 55));
                izquierda.setBorder(reducir ? margen(23, 25, 23, 18) : margen(31, 45, 32, 38));
                encabezado.setFont(encabezado.getFont().deriveFont(reducir ? 25f : 31f));
                establecimiento.setFont(establecimiento.getFont().deriveFont(reducir ? 17f : 21f));
                introduccion.setRows(reducir ? 3 : 2);
                exterior.revalidate();
            }
        });
    }

    private static BufferedImage cargar(String recurso) {
        try (var datos = PantallaBienvenida.class.getResourceAsStream("/interfaz/" + recurso)) {
            return datos != null ? ImageIO.read(datos) : null;
        } catch (IOException ex) {
            return null;
        }
    }

    private static final class Fotografia extends JPanel {
        private final BufferedImage foto;

        Fotografia() {
            super(new BorderLayout());
            foto = cargar("identidad/pasillo.png");
            setPreferredSize(new Dimension(525, 420));

            JPanel leyenda = transparente(new GridLayout(1, 5, 6, 0));
            leyenda.setBorder(margen(12, 20, 29, 20));
            for (int nivel = 1; nivel <= 5; nivel++) {
                JPanel grupo = transparente(new BorderLayout(0, 5));
                JPanel linea = panel(new BorderLayout(), IndicadorTriaje.color(nivel));
                linea.setPreferredSize(new Dimension(1, 3));
                grupo.add(linea, BorderLayout.NORTH);
                JTextArea nombre = textoLargo("T" + nivel + " " + IndicadorTriaje.nombre(nivel), 10, Color.WHITE);
                nombre.setRows(2);
                grupo.add(nombre);
                leyenda.add(grupo);
            }
            add(leyenda, BorderLayout.SOUTH);
        }

        @Override
        protected void paintComponent(Graphics grafico) {
            var g = (Graphics2D) grafico.create();
            g.setColor(PETROLEO);
            g.fillRect(0, 0, getWidth(), getHeight());
            if (foto != null) {
                double escala = Math.max((double) getWidth() / foto.getWidth(), (double) getHeight() / foto.getHeight());
                int ancho = (int) Math.ceil(escala * foto.getWidth());
                int alto = (int) Math.ceil(escala * foto.getHeight());
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(foto, (getWidth() - ancho) / 2, (getHeight() - alto) / 2, ancho, alto, this);
            }
            g.setPaint(new GradientPaint(0, getHeight() * .61f, new Color(14, 39, 52, 0),
                    0, getHeight(), new Color(14, 39, 52, 220)));
            g.fillRect(0, 0, getWidth(), getHeight());
            g.dispose();
        }
    }
}
