package interfaz;

import java.util.function.BiConsumer;
import java.awt.*;
import javax.swing.*;
import objetos.PacienteTriaje;

public final class AtencionPaciente extends JPanel {

    private final JTextField campoAfeccion = new JTextField(18);
    private final JTextArea campoReceta = new JTextArea(5, 18);
    private final JButton botonGuardar = new JButton("Guardar");

    public AtencionPaciente(PacienteTriaje episodio) {
        var paciente = episodio.paciente();

        setLayout(new BorderLayout());
        setBackground(new Color(151, 202, 219)); // azul muy claro

        // Panel central con borde y fondo blanco
        JPanel panelCentral = new JPanel(new GridBagLayout());
        panelCentral.setBackground(Color.WHITE);
        panelCentral.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(1, 138, 190), 2, true),
                BorderFactory.createEmptyBorder(25, 35, 25, 35)));

        JPanel formPanel = new JPanel(new BorderLayout());
        formPanel.setBackground(new Color(214, 232, 241));
        formPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(1, 138, 190), 4, true),
                BorderFactory.createEmptyBorder(15, 15, 15, 15)));
        formPanel.add(panelCentral, BorderLayout.CENTER);
        add(formPanel, BorderLayout.CENTER);

        GridBagConstraints pos = new GridBagConstraints();
        pos.insets = new Insets(10, 10, 10, 10);
        pos.anchor = GridBagConstraints.WEST;

        // Título
        pos.gridx = 0;
        pos.gridy = 0;
        pos.gridwidth = 2;
        JLabel lblTitulo = new JLabel("Atención al Paciente");
        lblTitulo.setFont(new Font("Tahoma", Font.BOLD, 26));
        lblTitulo.setForeground(new Color(1, 138, 190));
        lblTitulo.setHorizontalAlignment(SwingConstants.CENTER);
        panelCentral.add(lblTitulo, pos);

        Font labelFont = new Font("Tahoma", Font.BOLD, 15);
        Font campoFont = new Font("Tahoma", Font.PLAIN, 15);

        // Nombre
        pos.gridy++;
        pos.gridwidth = 1;
        JLabel lblNombre = new JLabel("Nombre del paciente:");
        lblNombre.setFont(labelFont);
        lblNombre.setForeground(new Color(1, 138, 190));
        panelCentral.add(lblNombre, pos);
        pos.gridx = 1;
        JLabel campoNombre = new JLabel(paciente.getNombre());
        campoNombre.setFont(campoFont);
        panelCentral.add(campoNombre, pos);

        // Apellidos
        pos.gridx = 0;
        pos.gridy++;
        JLabel lblApellidos = new JLabel("Apellidos:");
        lblApellidos.setFont(labelFont);
        lblApellidos.setForeground(new Color(1, 138, 190));
        panelCentral.add(lblApellidos, pos);
        pos.gridx = 1;
        JLabel campoApellidos = new JLabel(paciente.getApellidos());
        campoApellidos.setFont(campoFont);
        panelCentral.add(campoApellidos, pos);

        // Edad
        pos.gridx = 0;
        pos.gridy++;
        JLabel lblEdad = new JLabel("Edad:");
        lblEdad.setFont(labelFont);
        lblEdad.setForeground(new Color(1, 138, 190));
        panelCentral.add(lblEdad, pos);
        pos.gridx = 1;
        JLabel campoEdad = new JLabel(String.valueOf(paciente.getEdad()));
        campoEdad.setFont(campoFont);
        panelCentral.add(campoEdad, pos);

        // Domicilio
        pos.gridx = 0;
        pos.gridy++;
        JLabel lblDomicilio = new JLabel("Domicilio:");
        lblDomicilio.setFont(labelFont);
        lblDomicilio.setForeground(new Color(1, 138, 190));
        panelCentral.add(lblDomicilio, pos);
        pos.gridx = 1;
        JLabel campoDomicilio = new JLabel(paciente.getDomicilio());
        campoDomicilio.setFont(campoFont);
        panelCentral.add(campoDomicilio, pos);

        // Motivo
        pos.gridx = 0;
        pos.gridy++;
        JLabel lblMotivo = new JLabel("Motivo:");
        lblMotivo.setFont(labelFont);
        lblMotivo.setForeground(new Color(1, 138, 190));
        panelCentral.add(lblMotivo, pos);
        pos.gridx = 1;
        JLabel campoMotivo = new JLabel(episodio.motivo().descripcion());
        campoMotivo.setFont(campoFont);
        panelCentral.add(campoMotivo, pos);

        // Afección Médica
        pos.gridx = 0;
        pos.gridy++;
        JLabel lblAfeccion = new JLabel("Afección Médica:");
        lblAfeccion.setFont(labelFont);
        lblAfeccion.setForeground(new Color(1, 138, 190));
        panelCentral.add(lblAfeccion, pos);
        pos.gridx = 1;
        campoAfeccion.setFont(campoFont);
        campoAfeccion.setBorder(BorderFactory.createLineBorder(new Color(1, 138, 190), 2, true));
        panelCentral.add(campoAfeccion, pos);

        // Receta
        pos.gridx = 0;
        pos.gridy++;
        JLabel lblReceta = new JLabel("Receta:");
        lblReceta.setFont(labelFont);
        lblReceta.setForeground(new Color(1, 138, 190));
        panelCentral.add(lblReceta, pos);
        pos.gridx = 1;
        campoReceta.setFont(campoFont);
        campoReceta.setLineWrap(true);
        campoReceta.setWrapStyleWord(true);
        JScrollPane scrollReceta = new JScrollPane(campoReceta);
        scrollReceta.setBorder(BorderFactory.createLineBorder(new Color(1, 138, 190), 2, true));
        panelCentral.add(scrollReceta, pos);

        // Botón Guardar
        pos.gridx = 0;
        pos.gridy++;
        pos.gridwidth = 2;
        pos.anchor = GridBagConstraints.CENTER;
        botonGuardar.setFont(new Font("Tahoma", Font.BOLD, 16));
        botonGuardar.setBackground(new Color(1, 138, 190));
        botonGuardar.setForeground(Color.WHITE);
        botonGuardar.setFocusPainted(false);
        botonGuardar.setBorder(BorderFactory.createLineBorder(new Color(1, 138, 190), 2, true));
        botonGuardar.setCursor(new Cursor(Cursor.HAND_CURSOR));
        panelCentral.add(botonGuardar, pos);

    }

    public void alGuardar(BiConsumer<String, String> guardar) {
        botonGuardar.addActionListener(evento -> guardar.accept(campoAfeccion.getText(), campoReceta.getText()));
    }

    public void mostrarGuardando(boolean guardando) {
        botonGuardar.setEnabled(!guardando);
        campoAfeccion.setEditable(!guardando);
        campoReceta.setEditable(!guardando);
    }
}
