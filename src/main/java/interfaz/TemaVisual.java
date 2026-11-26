package interfaz;

import com.formdev.flatlaf.FlatLightLaf;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.InsetsUIResource;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.text.JTextComponent;

public final class TemaVisual {
    static final Color PETROLEO = Color.decode("#142C3B");
    static final Color MARCA = Color.decode("#147D75");
    static final Color MARCA_CLARA = Color.decode("#3FBBAD");
    static final Color SELECCION = Color.decode("#E8F6F5");
    static final Color LIENZO = Color.decode("#F6F8FA");
    static final Color SUPERFICIE = Color.WHITE;
    static final Color LECTURA = Color.decode("#F1F4F7");
    static final Color BORDE = Color.decode("#E2E8F0");
    static final Color BORDE_CAMPO = Color.decode("#CBD5E1");
    static final Color TEXTO = Color.decode("#334155");
    static final Color SECUNDARIO = Color.decode("#5F6E82");
    static final Color AYUDA = Color.decode("#687B91");
    static final Color TEXTO_ERROR = Color.decode("#B42318");
    static final Color ERROR_FONDO = Color.decode("#FEF2F2");
    static final Color ERROR_BORDE = Color.decode("#FECACA");
    static final Color AVISO = Color.decode("#92500E");
    static final Color AVISO_FONDO = Color.decode("#FFF7E8");
    static final Color AVISO_BORDE = Color.decode("#FDE5B4");
    static final Color INFO = Color.decode("#275985");
    static final Color INFO_FONDO = Color.decode("#EDF5FC");
    static final Color INFO_BORDE = Color.decode("#D6E7F8");

    static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final Font REGULAR = cargarFuente("Regular", Font.PLAIN);
    private static final Font MEDIA = cargarFuente("Medium", Font.PLAIN);
    private static final Font SEMINEGRITA = cargarFuente("SemiBold", Font.BOLD);
    private static final Font NEGRITA = cargarFuente("Bold", Font.BOLD);

    private TemaVisual() {}

    public static void instalar() {
        FlatLightLaf.setup();
        UIManager.put("defaultFont", REGULAR.deriveFont(14f));
        UIManager.put("Component.arc", 9);
        UIManager.put("TextComponent.arc", 9);
        UIManager.put("Button.arc", 9);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Component.focusColor", MARCA_CLARA);
        UIManager.put("Component.focusedBorderColor", MARCA);
        UIManager.put("Component.borderColor", BORDE_CAMPO);
        UIManager.put("TextField.inactiveBackground", LECTURA);
        UIManager.put("TextField.placeholderForeground", AYUDA);
        UIManager.put("TextArea.inactiveBackground", LECTURA);
        UIManager.put("Button.margin", new InsetsUIResource(8, 13, 8, 13));
        UIManager.put("Button.disabledBackground", BORDE);
        UIManager.put("Button.disabledText", SECUNDARIO);
        UIManager.put("Table.selectionBackground", SELECCION);
        UIManager.put("Table.selectionForeground", PETROLEO);
        UIManager.put("ScrollBar.width", 11);
    }

    private static Font cargarFuente(String peso, int alternativo) {
        try (var archivo = TemaVisual.class.getResourceAsStream("/interfaz/fuentes/Inter-" + peso + ".ttf")) {
            if (archivo != null) return Font.createFont(Font.TRUETYPE_FONT, archivo);
        } catch (IOException | FontFormatException ex) {
            return new Font(Font.SANS_SERIF, alternativo, 14);
        }
        return new Font(Font.SANS_SERIF, alternativo, 14);
    }

    static JLabel texto(String valor, float tamaño, Color color) {
        return etiqueta(valor, REGULAR.deriveFont(tamaño), color);
    }

    static JLabel destacado(String valor, float tamaño, Color color) {
        return etiqueta(valor, SEMINEGRITA.deriveFont(tamaño), color);
    }

    static JLabel titulo(String valor, float tamaño, Color color) {
        return etiqueta(valor, NEGRITA.deriveFont(tamaño), color);
    }

    private static JLabel etiqueta(String valor, Font fuente, Color color) {
        JLabel etiqueta = new JLabel(valor);
        etiqueta.putClientProperty("html.disable", true);
        etiqueta.setAlignmentX(Component.LEFT_ALIGNMENT);
        etiqueta.setFont(fuente);
        etiqueta.setForeground(color);
        return etiqueta;
    }

    static JPanel panel(LayoutManager layout, Color fondo) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(fondo);
        return panel;
    }

    static JPanel transparente(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    static JPanel columna(Color fondo) {
        JPanel panel = panel(null, fondo);
        panel.setOpaque(fondo != null);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }

    static Border margen(int arriba, int izquierda, int abajo, int derecha) {
        return BorderFactory.createEmptyBorder(arriba, izquierda, abajo, derecha);
    }

    static Border linea(int arriba, int izquierda, int abajo, int derecha) {
        return BorderFactory.createMatteBorder(arriba, izquierda, abajo, derecha, BORDE);
    }

    static JPanel superficie(LayoutManager gestor) {
        return redondeado(gestor, SUPERFICIE, BORDE, 12);
    }

    static JPanel redondeado(LayoutManager gestor, Color fondo, Color borde, int radio) {
        return new JPanel(gestor) {
            {
                setOpaque(false);
                if (borde != null) setBorder(margen(1, 1, 1, 1));
            }

            @Override
            protected void paintComponent(Graphics grafico) {
                Graphics2D g = (Graphics2D) grafico.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                var forma = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, radio, radio);
                g.setColor(fondo);
                g.fill(forma);
                if (borde != null) {
                    g.setColor(borde);
                    g.draw(forma);
                }
                g.dispose();
            }

            @Override
            protected void paintChildren(Graphics grafico) {
                Graphics2D g = (Graphics2D) grafico.create();
                g.clip(new RoundRectangle2D.Double(1, 1, getWidth() - 2, getHeight() - 2, radio, radio));
                super.paintChildren(g);
                g.dispose();
            }
        };
    }

    static JLabel insignia(String texto, Color frente, Color fondo, Color borde) {
        JLabel etiqueta = new JLabel(texto) {
            @Override
            protected void paintComponent(Graphics grafico) {
                Graphics2D g = (Graphics2D) grafico.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(getBackground());
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 7, 7);
                g.setColor(borde);
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 7, 7);
                g.dispose();
                super.paintComponent(grafico);
            }
        };
        etiqueta.putClientProperty("html.disable", true);
        etiqueta.setAlignmentX(Component.LEFT_ALIGNMENT);
        etiqueta.setFont(SEMINEGRITA.deriveFont(11f));
        etiqueta.setForeground(frente);
        etiqueta.setBackground(fondo);
        etiqueta.setBorder(margen(3, 7, 3, 7));
        return etiqueta;
    }

    static JButton boton(String texto, String icono, boolean principal) {
        JButton boton = new JButton(texto);
        boton.setFont(SEMINEGRITA.deriveFont(13f));
        boton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        boton.setIconTextGap(7);
        boton.putClientProperty("FlatLaf.style", principal
                ? "background: #147D75; foreground: #FFFFFF; borderColor: #147D75; hoverBackground: #0F665F; focusedBackground: #147D75; hoverBorderColor: #0F665F; pressedBackground: #0E5B57; default.background: #147D75; default.foreground: #FFFFFF; default.hoverBackground: #0F665F; default.focusedBackground: #147D75; default.borderColor: #147D75; default.focusColor: #3FBBAD"
                : "background: #FFFFFF; foreground: #142C3B; borderColor: #CBD5E1; hoverBackground: #F1F4F7");
        icono(boton, icono, principal);
        return boton;
    }

    static void icono(JButton boton, String icono, boolean principal) {
        boton.setIcon(icono == null ? null : Iconos.obtener(icono, 17, principal ? Color.WHITE : SECUNDARIO));
        boton.setDisabledIcon(icono == null ? null : Iconos.obtener(icono, 17, AYUDA));
    }

    static JPanel cabecera(String nombre, Component... extras) {
        JPanel cabecera = panel(new BorderLayout(14, 0), SUPERFICIE);
        cabecera.setBorder(BorderFactory.createCompoundBorder(linea(0, 0, 1, 0), margen(8, 27, 8, 27)));
        JPanel titulos = transparente(null);
        titulos.setLayout(new BoxLayout(titulos, BoxLayout.X_AXIS));
        titulos.add(destacado(nombre, 16, PETROLEO));
        for (Component extra : extras) {
            if (extra instanceof JTextField campo) {
                Dimension tamaño = campo.getPreferredSize();
                campo.setMinimumSize(tamaño);
                campo.setMaximumSize(tamaño);
            }
            titulos.add(Box.createHorizontalStrut(13));
            titulos.add(extra);
        }
        JPanel centrado = transparente(new GridBagLayout());
        var c = new GridBagConstraints();
        c.weightx = 1;
        c.anchor = GridBagConstraints.WEST;
        centrado.add(titulos, c);
        cabecera.add(centrado, BorderLayout.CENTER);
        cabecera.setPreferredSize(new Dimension(0, 60));
        return cabecera;
    }

    static JPanel vacio(String icono, String titulo, String descripcion, JButton accion) {
        JPanel bloque = columna(null);
        JLabel figura = new JLabel("", Iconos.obtener(icono, 20, SECUNDARIO), SwingConstants.CENTER);
        figura.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDE, 1, true),
                margen(9, 9, 9, 9)));
        figura.setOpaque(true);
        figura.setBackground(SUPERFICIE);
        figura.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel encabezado = destacado(titulo, 15, PETROLEO);
        encabezado.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel detalle = texto("", 13, SECUNDARIO);
        detalle.putClientProperty("html.disable", false);
        detalle.setText("<html><div style='width:245px;text-align:center'>"
                + descripcion.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") + "</div></html>");
        detalle.setAlignmentX(Component.CENTER_ALIGNMENT);

        bloque.add(figura);
        bloque.add(Box.createVerticalStrut(11));
        bloque.add(encabezado);
        bloque.add(Box.createVerticalStrut(6));
        bloque.add(detalle);
        if (accion != null) {
            bloque.add(Box.createVerticalStrut(7));
            accion.setAlignmentX(Component.CENTER_ALIGNMENT);
            bloque.add(accion);
        }

        JPanel contenedor = transparente(new GridBagLayout());
        var c = new GridBagConstraints();
        c.weightx = 1;
        c.weighty = 1;
        c.anchor = GridBagConstraints.NORTH;
        c.insets = new Insets(78, 16, 16, 16);
        contenedor.add(bloque, c);
        return contenedor;
    }

    static JTextArea textoLargo(String valor, float tamaño, Color color) {
        JTextArea texto = new JTextArea(valor);
        texto.setEditable(false);
        texto.setFocusable(false);
        texto.setOpaque(false);
        texto.setBorder(null);
        texto.setMargin(new Insets(0, 0, 0, 0));
        texto.setAlignmentX(Component.LEFT_ALIGNMENT);
        texto.setColumns(1);
        texto.setLineWrap(true);
        texto.setWrapStyleWord(true);
        texto.setFont(REGULAR.deriveFont(tamaño));
        texto.setForeground(color);
        return texto;
    }

    static JScrollPane scroll(JComponent contenido) {
        JScrollPane scroll = new JScrollPane(contenido);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setViewportBorder(null);
        scroll.getViewport().setBackground(contenido.getBackground());
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        return scroll;
    }

    static final class PanelDesplazable extends JPanel implements Scrollable {
        PanelDesplazable(LayoutManager gestor, Color fondo) {
            super(gestor);
            setBackground(fondo);
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle area, int orientacion, int dir) { return 18; }
        @Override public int getScrollableBlockIncrement(Rectangle area, int orientacion, int dir) { return area.height; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    static void alturaCampo(JTextField campo) {
        campo.setPreferredSize(new Dimension(campo.getPreferredSize().width, 37));
    }

    static void escuchar(JTextComponent campo, Runnable cambio) {
        campo.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { cambio.run(); }
            @Override public void removeUpdate(DocumentEvent e) { cambio.run(); }
            @Override public void changedUpdate(DocumentEvent e) { cambio.run(); }
        });
    }

    static void prepararTabla(JTable tabla, int alto) {
        tabla.setFont(REGULAR.deriveFont(13f));
        tabla.setForeground(TEXTO);
        tabla.setBackground(SUPERFICIE);
        tabla.setSelectionBackground(SELECCION);
        tabla.setSelectionForeground(PETROLEO);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setRowHeight(alto);
        tabla.setShowGrid(false);
        tabla.setIntercellSpacing(new Dimension(0, 0));
        tabla.setFillsViewportHeight(true);
        tabla.getTableHeader().setReorderingAllowed(false);
        tabla.getTableHeader().setPreferredSize(new Dimension(0, 36));
        tabla.getTableHeader().setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object valor, boolean seleccionado,
                                                            boolean foco, int fila, int columna) {
                JLabel texto = destacado(valor.toString(), 11, SECUNDARIO);
                texto.setOpaque(true);
                texto.setBackground(LIENZO);
                texto.setBorder(BorderFactory.createCompoundBorder(linea(0, 0, 1, 0), margen(0, 13, 0, 8)));
                return texto;
            }
        });
        tabla.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object valor, boolean seleccionado,
                                                            boolean foco, int fila, int columna) {
                JLabel celda = (JLabel) super.getTableCellRendererComponent(t, valor, seleccionado, foco, fila, columna);
                celda.putClientProperty("html.disable", true);
                celda.setFont(MEDIA.deriveFont(13f));
                celda.setToolTipText(valor == null ? null : valor.toString());
                celda.setBorder(bordeCelda(seleccionado, columna));
                return celda;
            }
        });
    }

    static Border bordeCelda(boolean seleccionada, int columna) {
        boolean marcar = seleccionada && columna == 0;
        Border borde = BorderFactory.createMatteBorder(0, marcar ? 3 : 0, 1, 0, marcar ? MARCA_CLARA : BORDE);
        return BorderFactory.createCompoundBorder(borde, margen(3, marcar ? 10 : 13, 3, 8));
    }
}
