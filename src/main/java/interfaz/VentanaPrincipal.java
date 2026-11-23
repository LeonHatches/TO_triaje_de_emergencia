package interfaz;

import java.awt.*;
import javax.swing.*;

public final class VentanaPrincipal extends JFrame implements Colores {
    private final CardLayout tarjetas = new CardLayout();
    private final JPanel contenido = new JPanel(tarjetas);
    private final JButton listado = crearBoton("Ver listado de pacientes");
    private AtencionPaciente atencion;

    public VentanaPrincipal(PanelIngresarPaciente ingreso, ListaPacientes cola, BuscarPacientes busqueda) {
        setTitle("Sistema de Triaje Médico");
        setSize(900, 600);
        setMinimumSize(new Dimension(790, 540));
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JPanel lateral = new JPanel();
        lateral.setLayout(new BoxLayout(lateral, BoxLayout.Y_AXIS));
        lateral.setPreferredSize(new Dimension(220, 600));
        lateral.setBackground(AZUL_CLARO);
        lateral.setBorder(BorderFactory.createLineBorder(AZUL_BRILLANTE));
        JButton ingresar = crearBoton("Ingresar Paciente");
        JButton buscar = crearBoton("Buscar Paciente");
        JButton salir = crearBoton("Salir");
        lateral.add(Box.createVerticalStrut(40));
        for (JButton boton : new JButton[]{ingresar, listado, buscar, salir}) {
            lateral.add(boton);
            lateral.add(Box.createVerticalStrut(20));
        }
        add(lateral, BorderLayout.WEST);

        contenido.setBorder(BorderFactory.createLineBorder(AZUL_BRILLANTE));
        contenido.add(ingreso, "ingresar");
        contenido.add(cola, "listado");
        contenido.add(busqueda, "buscar");
        add(contenido, BorderLayout.CENTER);

        ingresar.addActionListener(evento -> mostrar("ingresar"));
        listado.addActionListener(evento -> mostrar("listado"));
        buscar.addActionListener(evento -> mostrar("buscar"));
        salir.addActionListener(evento -> dispatchEvent(
                new java.awt.event.WindowEvent(this, java.awt.event.WindowEvent.WINDOW_CLOSING)));
    }

    public void alMostrarCola(Runnable actualizar) {
        listado.addActionListener(evento -> actualizar.run());
    }

    public void mostrarAtencion(AtencionPaciente panel) {
        if (atencion != null) {
            contenido.remove(atencion);
        }
        atencion = panel;
        contenido.add(panel, "atencion");
        mostrar("atencion");
    }

    public void mostrarTablaPacientes() {
        mostrar("listado");
    }

    private void mostrar(String tarjeta) {
        tarjetas.show(contenido, tarjeta);
        if (!"atencion".equals(tarjeta) && atencion != null) {
            contenido.remove(atencion);
            atencion = null;
        }
    }

    private static JButton crearBoton(String texto) {
        JButton btn = new JButton(texto);
        btn.setAlignmentX(Component.CENTER_ALIGNMENT);
        btn.setMaximumSize(new Dimension(200, 40));
        btn.setFocusPainted(false);
        btn.setBackground(AZUL_BRILLANTE);
        btn.setForeground(Color.WHITE);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createLineBorder(Color.WHITE, 2));
        return btn;
    }
}
