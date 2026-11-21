package interfaz;

import java.awt.*;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import objetos.Motivo;
import objetos.Paciente;

public final class PanelIngresarPaciente extends JPanel {
    public record Formulario(String nombre, String apellidos, String edad, String domicilio, String dni,
                             Integer motivo) {}

    private final JTextField campoBuscarDni = new JTextField(10);
    private final JTextField campoNombre = new JTextField();
    private final JTextField campoApellido = new JTextField();
    private final JTextField campoEdad = new JTextField();
    private final JTextField campoDomicilio = new JTextField();
    private final JTextField campoDni = new JTextField();
    private final JComboBox<Motivo> comboMotivo = new JComboBox<>();
    private final JButton btnBuscar = new JButton("Buscar");
    private final JButton botonRegistrar = new JButton("Registrar paciente");
    private final JLabel tituloBienvenida = new JLabel("BIENVENIDO AL SISTEMA CLÍNICO");
    private final JLabel labelNombre, labelApellido, labelEdad, labelDomicilio, labelDniFormulario, labelMotivo;

    public PanelIngresarPaciente(List<Motivo> motivos) {
        setBackground(Color.decode("#E6F4F7"));
        setLayout(new GridBagLayout());
        setBorder(new EmptyBorder(30, 30, 30, 30));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTH;
        gbc.weightx = 1;
        gbc.weighty = 0;

        // Título principal
        tituloBienvenida.setFont(new Font("Tahoma", Font.BOLD, 32));
        tituloBienvenida.setForeground(Color.decode("#018ABE"));
        tituloBienvenida.setHorizontalAlignment(SwingConstants.CENTER);
        tituloBienvenida.setBorder(new EmptyBorder(10, 0, 20, 0));
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = GridBagConstraints.REMAINDER;
        add(tituloBienvenida, gbc);

        // Panel para buscar paciente por DNI
        gbc.gridy = 1;
        JPanel panelSuperior = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        panelSuperior.setBackground(Color.decode("#E6F4F7"));
        JLabel labelDniBuscar = new JLabel("DNI:");
        labelDniBuscar.setFont(new Font("Tahoma", Font.BOLD, 16));
        labelDniBuscar.setForeground(Color.decode("#018ABE"));
        campoBuscarDni.setFont(new Font("Tahoma", Font.PLAIN, 15));
        campoBuscarDni.setPreferredSize(new Dimension(120, 32));
        estiloBoton(btnBuscar);
        btnBuscar.setPreferredSize(new Dimension(100, 32));
        panelSuperior.add(labelDniBuscar);
        panelSuperior.add(campoBuscarDni);
        panelSuperior.add(btnBuscar);
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        add(panelSuperior, gbc);

        // Combo para motivos de consulta
        comboMotivo.setBackground(Color.WHITE);
        comboMotivo.setForeground(Color.DARK_GRAY);
        comboMotivo.setFont(new Font("Tahoma", Font.PLAIN, 13));
        comboMotivo.setBorder(new LineBorder(Color.decode("#018ABE"), 2, true));

        for (Motivo motivo : motivos) {
            comboMotivo.addItem(motivo);
        }
        comboMotivo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> lista, Object valor, int indice,
                                                          boolean seleccionado, boolean enfocado) {
                Object texto = valor;
                if (valor instanceof Motivo motivo) {
                    texto = "%s (T%d, P%d)".formatted(motivo.descripcion(), motivo.triaje(), motivo.prioridad());
                }
                return super.getListCellRendererComponent(lista, texto, indice, seleccionado, enfocado);
            }
        });
        comboMotivo.setSelectedIndex(-1);

        int fila = 2;
        // Etiquetas y campos para datos personales
        labelNombre = new JLabel("Nombre:");
        labelNombre.setFont(new Font("Tahoma", Font.BOLD, 15));
        labelNombre.setForeground(Color.decode("#018ABE"));
        campoNombre.setFont(new Font("Tahoma", Font.PLAIN, 15));
        addCampo(labelNombre, campoNombre, gbc, fila++);

        labelApellido = new JLabel("Apellido:");
        labelApellido.setFont(new Font("Tahoma", Font.BOLD, 15));
        labelApellido.setForeground(Color.decode("#018ABE"));
        campoApellido.setFont(new Font("Tahoma", Font.PLAIN, 15));
        addCampo(labelApellido, campoApellido, gbc, fila++);

        labelEdad = new JLabel("Edad:");
        labelEdad.setFont(new Font("Tahoma", Font.BOLD, 15));
        labelEdad.setForeground(Color.decode("#018ABE"));
        campoEdad.setFont(new Font("Tahoma", Font.PLAIN, 15));
        addCampo(labelEdad, campoEdad, gbc, fila++);

        labelDomicilio = new JLabel("Domicilio:");
        labelDomicilio.setFont(new Font("Tahoma", Font.BOLD, 15));
        labelDomicilio.setForeground(Color.decode("#018ABE"));
        campoDomicilio.setFont(new Font("Tahoma", Font.PLAIN, 15));
        addCampo(labelDomicilio, campoDomicilio, gbc, fila++);

        labelDniFormulario = new JLabel("DNI:");
        labelDniFormulario.setFont(new Font("Tahoma", Font.BOLD, 15));
        labelDniFormulario.setForeground(Color.decode("#018ABE"));
        campoDni.setFont(new Font("Tahoma", Font.PLAIN, 15));
        addCampo(labelDniFormulario, campoDni, gbc, fila++);

        labelMotivo = new JLabel("Motivo:");
        labelMotivo.setFont(new Font("Tahoma", Font.BOLD, 15));
        labelMotivo.setForeground(Color.decode("#018ABE"));
        comboMotivo.setFont(new Font("Tahoma", Font.PLAIN, 15));
        gbc.gridx = 0;
        gbc.gridy = fila;
        gbc.gridwidth = 1;
        add(labelMotivo, gbc);

        gbc.gridx = 1;
        add(comboMotivo, gbc);

        fila++;

        // Botón para registrar paciente
        estiloBoton(botonRegistrar);
        botonRegistrar.setFont(new Font("Tahoma", Font.BOLD, 15));
        botonRegistrar.setPreferredSize(new Dimension(180, 38));
        gbc.gridx = 0;
        gbc.gridy = fila;
        gbc.gridwidth = 2;
        add(botonRegistrar, gbc);
        gbc.gridx = 0;
        gbc.gridy = ++fila;
        gbc.weighty = 1; // Rellena el espacio restante abajo
        add(Box.createVerticalGlue(), gbc);

        // Oculta los campos al inicio
        setCamposVisibles(false);

        campoDni.setEditable(false);
    }

    public void alBuscar(Consumer<String> buscar) {
        campoBuscarDni.addActionListener(evento -> buscar.accept(campoBuscarDni.getText()));
        btnBuscar.addActionListener(evento -> buscar.accept(campoBuscarDni.getText()));
    }

    public void alEnviar(Consumer<Formulario> enviar) {
        botonRegistrar.addActionListener(evento -> {
            Motivo motivo = (Motivo) comboMotivo.getSelectedItem();
            enviar.accept(new Formulario(campoNombre.getText(), campoApellido.getText(), campoEdad.getText(),
                    campoDomicilio.getText(), campoDni.getText(), motivo == null ? null : motivo.codigo()));
        });
    }

    public void mostrarNuevo(String dni) {
        campoDni.setText(dni);
        botonRegistrar.setText("Registrar paciente");
        editarIdentidad(true);
        setCamposVisibles(true);
        tituloBienvenida.setVisible(false);
        campoNombre.requestFocusInWindow();
    }

    public void mostrarPaciente(Paciente paciente) {
        campoNombre.setText(paciente.getNombre());
        campoApellido.setText(paciente.getApellidos());
        campoEdad.setText(Integer.toString(paciente.getEdad()));
        campoDomicilio.setText(paciente.getDomicilio());
        campoDni.setText(paciente.getDni());
        botonRegistrar.setText("Agregar a la cola");
        editarIdentidad(false);
        setCamposVisibles(true);
        tituloBienvenida.setVisible(false);
        comboMotivo.requestFocusInWindow();
    }

    public void limpiarFormulario() {
        for (JTextField campo : new JTextField[]{campoNombre, campoApellido, campoEdad, campoDomicilio, campoDni}) {
            campo.setText("");
        }
        comboMotivo.setSelectedIndex(-1);
        setCamposVisibles(false);
        tituloBienvenida.setVisible(true);
    }

    public void mostrarOcupado(boolean ocupado) {
        campoBuscarDni.setEnabled(!ocupado);
        btnBuscar.setEnabled(!ocupado);
        botonRegistrar.setEnabled(!ocupado);
        comboMotivo.setEnabled(!ocupado);
        for (JTextField campo : new JTextField[]{campoNombre, campoApellido, campoEdad, campoDomicilio}) {
            campo.setEnabled(!ocupado);
        }
    }

    private void editarIdentidad(boolean editable) {
        campoNombre.setEditable(editable);
        campoApellido.setEditable(editable);
        campoEdad.setEditable(editable);
        campoDomicilio.setEditable(editable);
    }

    // Agrega etiqueta y campo al panel
    private void addCampo(JLabel etiqueta, JTextField campo, GridBagConstraints gbc, int fila) {
        gbc.gridx = 0;
        gbc.gridy = fila;
        gbc.gridwidth = 1;
        add(etiqueta, gbc);

        gbc.gridx = 1;
        add(campo, gbc);
    }

    // Muestra u oculta los campos del formulario
    private void setCamposVisibles(boolean visible) {
        labelNombre.setVisible(visible);
        campoNombre.setVisible(visible);
        labelApellido.setVisible(visible);
        campoApellido.setVisible(visible);
        labelEdad.setVisible(visible);
        campoEdad.setVisible(visible);
        labelDomicilio.setVisible(visible);
        campoDomicilio.setVisible(visible);
        labelDniFormulario.setVisible(visible);
        campoDni.setVisible(visible);
        labelMotivo.setVisible(visible);
        comboMotivo.setVisible(visible);
        botonRegistrar.setVisible(visible);
    }

    // Aplica estilo a los botones
    private void estiloBoton(JButton boton) {
        boton.setBackground(Color.decode("#018ABE"));
        boton.setForeground(Color.WHITE);
        boton.setFont(new Font("Tahoma", Font.BOLD, 13));
        boton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        boton.setFocusPainted(false);
        boton.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
    }

}
