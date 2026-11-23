package interfaz;

import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;
import objetos.Paciente;
import objetos.Registro;

public final class BuscarPacientes extends JPanel implements Colores {


    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final JTextField campoBusqueda = new JTextField();
    private final JButton botonBuscar = new JButton("Buscar");
    private final JPanel panelPaciente = new JPanel();

    public BuscarPacientes() {
        // Configuración del layout principal y bordes
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        setBackground(AZUL_MUY_CLARO);

        // Panel superior con título y buscador
        JPanel panelSuperior = new JPanel();
        panelSuperior.setLayout(new BoxLayout(panelSuperior, BoxLayout.Y_AXIS));
        panelSuperior.setBackground(AZUL_MUY_CLARO);

        // Título principal
        JLabel titulo = new JLabel("Búsqueda de información del paciente ");
        titulo.setFont(new Font("Tahoma", Font.BOLD, 30));
        titulo.setAlignmentX(Component.CENTER_ALIGNMENT);
        titulo.setBorder(BorderFactory.createEmptyBorder(10, 0, 10, 0));
        titulo.setForeground(AZUL_BRILLANTE);
        panelSuperior.add(titulo);

        // Panel de búsqueda por DNI
        JPanel buscador = new JPanel(new FlowLayout(FlowLayout.CENTER));
        buscador.setBackground(AZUL_MUY_CLARO);
        campoBusqueda.setPreferredSize(new Dimension(250, 30));
        campoBusqueda.setBorder(BorderFactory.createCompoundBorder(
                campoBusqueda.getBorder(),
                BorderFactory.createEmptyBorder(5, 10, 5, 10)));
        botonBuscar.setBackground(AZUL_BRILLANTE);
        botonBuscar.setForeground(Color.WHITE);
        botonBuscar.setFocusPainted(false);

        // Etiqueta y componentes de búsqueda
        buscador.add(new JLabel("Buscar por DNI: "));
        buscador.add(campoBusqueda);
        buscador.add(botonBuscar);

        panelSuperior.add(buscador);
        add(panelSuperior, BorderLayout.NORTH);

        // Panel donde se muestra la información del paciente
        panelPaciente.setLayout(new BoxLayout(panelPaciente, BoxLayout.Y_AXIS));

        // Se agrega el panel de paciente al centro
        add(panelPaciente, BorderLayout.CENTER);
    }


    public void alBuscar(Consumer<String> buscar) {
        campoBusqueda.addActionListener(evento -> buscar.accept(campoBusqueda.getText()));
        botonBuscar.addActionListener(evento -> buscar.accept(campoBusqueda.getText()));
    }

    public void mostrarFicha(Paciente paciente, List<Registro> historial) {
        // Limpia el panel antes de mostrar nueva información
        panelPaciente.removeAll();

        // Configura el fondo y borde del panel
        panelPaciente.setBackground(Color.WHITE);
        panelPaciente.setBorder(BorderFactory.createLineBorder(AZUL_BRILLANTE, 2));

        // Título de la sección de información
        JLabel tituloInfo = new JLabel("Información del paciente");
        tituloInfo.setFont(new Font("Tahoma", Font.BOLD, 30));
        tituloInfo.setAlignmentX(Component.CENTER_ALIGNMENT);
        tituloInfo.setBorder(BorderFactory.createEmptyBorder(10, 0, 10, 0));
        tituloInfo.setForeground(AZUL_BRILLANTE);
        panelPaciente.add(tituloInfo);

        // Panel con los datos personales del paciente
        JPanel panelPacienteInfo = new JPanel(new GridLayout(4, 2, 10, 2));
        panelPacienteInfo.setMaximumSize(new Dimension(600, 100));
        panelPacienteInfo.setBackground(Color.WHITE);
        panelPacienteInfo.setBorder(BorderFactory.createLineBorder(AZUL_CLARO, 1));

        // Etiquetas y valores de los datos personales
        String[] labels = { "Nombre:", "Apellidos:", "Edad:", "Domicilio:" };
        String[] pacienteInf = { paciente.getNombre(), paciente.getApellidos(),
                paciente.getEdad() + "", paciente.getDomicilio() };

        for (int i = 0; i < labels.length; i++) {
            JLabel label = new JLabel(labels[i]);
            label.setBackground(Color.WHITE);
            label.setOpaque(true);
            panelPacienteInfo.add(label);

            JLabel info = new JLabel(pacienteInf[i]);
            info.setBackground(Color.WHITE);
            info.setOpaque(true);
            panelPacienteInfo.add(info);
        }

        panelPaciente.add(panelPacienteInfo);
        panelPaciente.add(Box.createVerticalStrut(8));


        if (historial.isEmpty()) {
            // Si no tiene historial, muestra mensaje
            JLabel mensajeHistorial = new JLabel("\"El paciente todavía no tiene un historial\"");
            mensajeHistorial.setFont(new Font("Tahoma", Font.BOLD, 26));
            mensajeHistorial.setAlignmentX(Component.CENTER_ALIGNMENT);
            mensajeHistorial.setBorder(BorderFactory.createEmptyBorder(20, 0, 10, 0));
            mensajeHistorial.setMaximumSize(new Dimension(1000, 20));
            mensajeHistorial.setBackground(Color.WHITE);
            mensajeHistorial.setOpaque(true);
            mensajeHistorial.setForeground(AZUL_BRILLANTE);
            JPanel mensaje = new JPanel(new FlowLayout(FlowLayout.CENTER));
            mensaje.setBackground(Color.WHITE);
            mensaje.add(mensajeHistorial);
            panelPaciente.add(mensaje);
        } else {
            // Si tiene historial, muestra la tabla de registros
            JLabel tituloHistorial = new JLabel("Historial del Paciente");
            tituloHistorial.setFont(new Font("Tahoma", Font.BOLD, 30));
            tituloHistorial.setAlignmentX(Component.CENTER_ALIGNMENT);
            tituloHistorial.setBorder(BorderFactory.createEmptyBorder(10, 0, 10, 0));
            tituloHistorial.setBackground(Color.WHITE);
            tituloHistorial.setOpaque(true);
            tituloHistorial.setForeground(AZUL_BRILLANTE);
            panelPaciente.add(tituloHistorial);

            // Columnas de la tabla
            String[] columnas = { "Fecha y hora de atención", "Motivo", "Afección médica", "Receta" };
            Object[][] datos = new Object[historial.size()][columnas.length];

            // Llena la tabla con los registros del historial
            int i = 0;
            for (Registro registro : historial) {
                datos[i] = new Object[] {
                        FECHA.format(registro.fin()),
                        registro.episodio().motivo().descripcion(),
                        registro.enfermedad(),
                        registro.receta()
                };
                i++;
            }

            // Crea la tabla y la configura
            JTable tabla = new JTable(datos, columnas);
            tabla.setRowHeight(40);
            tabla.getTableHeader().setBackground(AZUL_BRILLANTE);
            tabla.getTableHeader().setForeground(Color.WHITE);
            tabla.getTableHeader().setFont(new Font("Tahoma", Font.BOLD, 12));

            tabla.setGridColor(AZUL_CLARO);
            tabla.setShowGrid(true);
            tabla.setFont(new Font("Tahoma", Font.PLAIN, 11));
            tabla.setBackground(Color.WHITE);
            tabla.setSelectionBackground(AZUL_CLARO);
            tabla.setSelectionForeground(AZUL_OSCURO);
            tabla.setDefaultEditor(Object.class, null); // Solo lectura

            // Agrega la tabla con scroll al panel
            JScrollPane scrollTabla = new JScrollPane(tabla);
            scrollTabla.getViewport().setBackground(Color.WHITE);
            scrollTabla.setBackground(Color.WHITE);
            scrollTabla.setBorder(BorderFactory.createLineBorder(AZUL_CLARO, 2));

            panelPaciente.add(scrollTabla);
        }
        // Actualiza el panel para mostrar los cambios
        panelPaciente.revalidate();
        panelPaciente.repaint();
    }

    // Muestra un mensaje en el panel de paciente (por ejemplo, errores o avisos).

    public void mostrarMensaje(String mensaje) {
        // Limpia el panel antes de mostrar el mensaje
        panelPaciente.removeAll();

        // Crea y configura el mensaje
        JLabel texto = new JLabel(mensaje);
        texto.setFont(new Font("Tahoma", Font.BOLD, 26));
        texto.setAlignmentX(Component.CENTER_ALIGNMENT);
        texto.setBorder(BorderFactory.createEmptyBorder(20, 0, 10, 0));
        texto.setForeground(AZUL_BRILLANTE);

        // Agrega el mensaje al panel y actualiza
        panelPaciente.add(texto);
        panelPaciente.revalidate();
        panelPaciente.repaint();
    }
}