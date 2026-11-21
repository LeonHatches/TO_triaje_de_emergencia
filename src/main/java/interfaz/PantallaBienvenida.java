package interfaz;

import javax.swing.*;
import java.awt.*;

public final class PantallaBienvenida extends JFrame {

    public PantallaBienvenida(Runnable comenzar) {
        setTitle("Bienvenido");
        setSize(800, 500);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JPanel panelFondo = new JPanel() {
            Image fondo = new ImageIcon(getClass().getResource("fondo.png")).getImage();

            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                g.drawImage(fondo, 0, 0, getWidth(), getHeight(), this);
            }
        };
        panelFondo.setLayout(new BoxLayout(panelFondo, BoxLayout.Y_AXIS));
        panelFondo.setOpaque(false);
        panelFondo.setBorder(BorderFactory.createEmptyBorder(40, 60, 40, 60));

        //Título
        JLabel titulo = new JLabel("Bienvenido al sistema clínico");
        titulo.setAlignmentX(CENTER_ALIGNMENT);
        titulo.setFont(new Font("Tahoma", Font.BOLD, 28));
        titulo.setForeground(new Color(0x02457A)); // azul medio
        panelFondo.add(titulo);
        panelFondo.add(Box.createRigidArea(new Dimension(0, 80)));

        // Botón de empezar
        JButton btnEmpezar = new JButton("Empezar");
        btnEmpezar.setFont(new Font("Tahoma", Font.BOLD, 16));
        btnEmpezar.setBackground(new Color(0x018ABE));
        btnEmpezar.setForeground(Color.WHITE);
        btnEmpezar.setFocusPainted(false);
        btnEmpezar.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnEmpezar.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnEmpezar.setBorder(BorderFactory.createEmptyBorder(10, 30, 10, 30));
        panelFondo.add(btnEmpezar);
        panelFondo.add(Box.createRigidArea(new Dimension(0, 80)));

        // Descripción
        JLabel descripcion = new JLabel(
                "<html><div style='text-align: center; width: 500px;'>"
                        + "Este sistema permite registrar pacientes, priorizarlos por motivo médico<br>"
                        + "y organizar la atención médica eficientemente"
                        + "</div></html>");
        descripcion.setAlignmentX(Component.CENTER_ALIGNMENT);
        descripcion.setHorizontalAlignment(SwingConstants.CENTER);
        descripcion.setForeground(new Color(0x02457A));
        descripcion.setFont(new Font("Tahoma", Font.PLAIN, 14));
        panelFondo.add(descripcion);


        btnEmpezar.addActionListener(evento -> {
            comenzar.run();
            dispose();
        });

        setContentPane(panelFondo);
    }
}
