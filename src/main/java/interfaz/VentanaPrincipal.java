package interfaz;

import java.awt.*;
import java.awt.event.WindowEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.EnumMap;
import java.util.Map;
import javax.swing.*;
import static interfaz.TemaVisual.*;

public final class VentanaPrincipal extends JFrame {
    private enum Seccion { MONITOREO, ADMISION, COLA, PUESTOS, PACIENTES, SIMULADOR, ATENCION }

    private final CardLayout tarjetas = new CardLayout();
    private final JPanel contenido = new JPanel(tarjetas);
    private final Map<Seccion, JButton> navegacion = new EnumMap<>(Seccion.class);
    private final JLabel cantidad = insignia("0", Color.WHITE, Color.decode("#284655"), Color.decode("#284655"));
    private Runnable actualizarCola = () -> {};
    private Runnable actualizarPuestos = () -> {};
    private AtencionPaciente atencion;

    public VentanaPrincipal(Monitoreo monitoreo, PanelIngresarPaciente ingreso, ListaPacientes cola, PuestosAtencion puestos,
                           BuscarPacientes busqueda, Simulador simulador) {
        super("Sistema de Triaje Médico");
        setSize(1280, 760);
        setMinimumSize(new Dimension(960, 620));
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        add(menu(), BorderLayout.WEST);
        contenido.add(monitoreo, Seccion.MONITOREO.name());
        contenido.add(ingreso, Seccion.ADMISION.name());
        contenido.add(cola, Seccion.COLA.name());
        contenido.add(puestos, Seccion.PUESTOS.name());
        contenido.add(busqueda, Seccion.PACIENTES.name());
        contenido.add(simulador, Seccion.SIMULADOR.name());
        add(contenido, BorderLayout.CENTER);
        cola.alIrAdmision(() -> mostrar(Seccion.ADMISION));
        ingreso.alVerCola(this::mostrarTablaPacientes);
        ingreso.alVerPuestos(this::mostrarPuestos);
        mostrar(Seccion.ADMISION);
    }

    private JPanel menu() {
        JPanel lateral = panel(new BorderLayout(), PETROLEO);
        lateral.setPreferredSize(new Dimension(220, 0));
        Color suave = Color.decode("#B5C5D0");

        JPanel opciones = columna(PETROLEO);
        JPanel identidad = columna(PETROLEO);
        identidad.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Color.decode("#294251")), margen(16, 16, 14, 12)));
        identidad.add(titulo(IdentidadVisual.NOMBRE, 14, Color.WHITE));
        identidad.add(texto("“" + IdentidadVisual.ESTABLECIMIENTO + "”", 11, suave));
        identidad.setAlignmentX(LEFT_ALIGNMENT);
        opciones.add(identidad);
        opciones.add(Box.createVerticalStrut(16));
        JLabel emergencia = destacado("EMERGENCIA", 11, suave);
        emergencia.setBorder(margen(0, 19, 8, 0));
        opciones.add(emergencia);

        agregarOpcion(opciones, "Monitoreo", "info", Seccion.MONITOREO);
        agregarOpcion(opciones, "Admisión", "clipboard-plus", Seccion.ADMISION);
        agregarOpcion(opciones, "Cola de espera", "list-ordered", Seccion.COLA);
        agregarOpcion(opciones, "Atenciones", "stethoscope", Seccion.PUESTOS);
        agregarOpcion(opciones, "Pacientes", "users-round", Seccion.PACIENTES);
        agregarOpcion(opciones, "Simulador", "list-plus", Seccion.SIMULADOR);
        lateral.add(opciones, BorderLayout.NORTH);

        JButton salir = opcion("Salir");
        salir.setIcon(Iconos.obtener("log-out", 17, suave));
        salir.addActionListener(evento -> dispatchEvent(new WindowEvent(this, WindowEvent.WINDOW_CLOSING)));
        JPanel pie = panel(new BorderLayout(), PETROLEO);
        pie.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Color.decode("#294251")), margen(7, 9, 7, 9)));
        pie.add(salir);
        lateral.add(pie, BorderLayout.SOUTH);
        return lateral;
    }

    private void agregarOpcion(JPanel opciones, String nombre, String icono, Seccion seccion) {
        JButton boton = opcion(nombre);
        boton.putClientProperty("triaje.icono", icono);
        boton.addActionListener(e -> {
            if (seccion == Seccion.COLA) mostrarTablaPacientes();
            else if (seccion == Seccion.PUESTOS) mostrarPuestos();
            else mostrar(seccion);
        });
        if (seccion == Seccion.COLA) {
            boton.setLayout(new BorderLayout());
            boton.add(cantidad, BorderLayout.EAST);
            cantidad.setVisible(false);
        }

        JPanel fila = transparente(new BorderLayout());
        fila.setBorder(margen(2, 9, 2, 9));
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 41));
        fila.setAlignmentX(LEFT_ALIGNMENT);
        fila.add(boton);
        opciones.add(fila);
        navegacion.put(seccion, boton);
    }

    private JButton opcion(String nombre) {
        JButton boton = boton(nombre, null, false);
        boton.setHorizontalAlignment(SwingConstants.LEFT);
        boton.setPreferredSize(new Dimension(196, 38));
        boton.setMinimumSize(new Dimension(150, 38));
        aplicarEstado(boton, false);
        boton.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { actualizarBorde(boton); }
            @Override public void focusLost(FocusEvent e) { actualizarBorde(boton); }
        });
        return boton;
    }

    private void aplicarEstado(JButton boton, boolean activa) {
        boton.putClientProperty("triaje.activa", activa);
        boton.putClientProperty("FlatLaf.style", activa
                ? "background: #263E4C; foreground: #FFFFFF; hoverBackground: #2D4859; focusedBackground: #263E4C"
                : "background: #142C3B; foreground: #B5C5D0; hoverBackground: #263E4C; focusedBackground: #203845");
        actualizarBorde(boton);
        if (boton.getClientProperty("triaje.icono") instanceof String icono) {
            boton.setIcon(Iconos.obtener(icono, 17, activa ? MARCA_CLARA : Color.decode("#B5C5D0")));
        }
        boton.getAccessibleContext().setAccessibleDescription(activa ? "Sección activa" : null);
    }

    private void actualizarBorde(JButton boton) {
        boolean activa = Boolean.TRUE.equals(boton.getClientProperty("triaje.activa"));
        Color acento = activa || boton.isFocusOwner() ? MARCA_CLARA : PETROLEO;
        boton.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 3, 0, 0, acento), margen(8, 10, 8, 11)));
    }

    public void alMostrarCola(Runnable actualizar) {
        actualizarCola = actualizar;
    }

    public void mostrarCantidadEnCola(int total) {
        cantidad.setText(Integer.toString(total));
        cantidad.setVisible(total > 0);
        navegacion.get(Seccion.COLA).getAccessibleContext().setAccessibleName("Cola de espera, " + total + " pendientes");
    }

    public void mostrarAtencion(AtencionPaciente panel) {
        if (atencion != null) contenido.remove(atencion);
        atencion = panel;
        contenido.add(panel, Seccion.ATENCION.name());
        mostrar(Seccion.ATENCION);
    }

    public void alMostrarPuestos(Runnable actualizar) {
        actualizarPuestos = actualizar;
    }

    public void mostrarPuestos() {
        mostrar(Seccion.PUESTOS);
        actualizarPuestos.run();
    }

    public void mostrarTablaPacientes() {
        mostrar(Seccion.COLA);
        refrescarCola();
    }

    public void refrescarCola() {
        actualizarCola.run();
    }

    private void mostrar(Seccion seccion) {
        tarjetas.show(contenido, seccion.name());
        Seccion activa = seccion == Seccion.ATENCION ? Seccion.PUESTOS : seccion;
        navegacion.forEach((clave, boton) -> aplicarEstado(boton, clave == activa));
        if (seccion != Seccion.ATENCION && atencion != null) {
            contenido.remove(atencion);
            atencion = null;
        }
    }
}
