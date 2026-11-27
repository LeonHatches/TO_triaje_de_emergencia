package interfaz;

import java.awt.*;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import objetos.Paciente;
import objetos.SituacionPaciente;
import objetos.Registro;
import static interfaz.TemaVisual.*;

public final class BuscarPacientes extends JPanel {
    private static final String[] COLUMNAS = {"FECHA Y HORA", "MOTIVO", "AFECCIÓN MÉDICA", "RECETA"};
    private final CampoDni dni = new CampoDni();
    private final JButton buscar = boton("Buscar", "search", true);
    private final JLabel errorDni = texto("", 12, TEXTO_ERROR);
    private final JPanel resultado = panel(new BorderLayout(), LIENZO);
    private List<Registro> registros = List.of();
    private JTable tabla;
    private long seleccionado = -1;

    public BuscarPacientes() {
        super(new BorderLayout());
        setBackground(LIENZO);
        dni.setPreferredSize(new Dimension(222, 38));
        errorDni.setIcon(Iconos.obtener("circle-alert", 14, TEXTO_ERROR));
        errorDni.setVisible(false);
        add(cabecera("Pacientes", dni, buscar, errorDni), BorderLayout.NORTH);
        add(resultado);
        inicial();
        escuchar(dni, () -> {
            errorDni.setVisible(false);
            dni.putClientProperty("JComponent.outline", null);
        });
    }

    public void alBuscar(Consumer<String> consultar) {
        buscar.addActionListener(evento -> consultar.accept(dni.getText()));
        dni.addActionListener(evento -> {
            if (buscar.isEnabled()) consultar.accept(dni.getText());
        });
    }

    public void mostrarBuscando() {
        mostrarCargando(true);
        mostrar(vacio("loader-circle", "Buscando paciente…", "Consultando la ficha y el historial.", null));
    }

    public void mostrarErrorDni(String mensaje) {
        inicial();
        errorDni.setText(mensaje);
        errorDni.setVisible(true);
        dni.putClientProperty("JComponent.outline", "error");
        dni.requestFocusInWindow();
    }

    public void mostrarNoEncontrado() {
        mostrarCargando(false);
        mostrar(vacio("user-round-search", "Paciente no registrado",
                "Verifica el DNI o ingresa a Admisión para registrar al paciente.", null));
    }

    public void mostrarErrorConsulta(String mensaje) {
        mostrarCargando(false);
        mostrar(vacio("circle-alert", "No se pudo consultar al paciente", mensaje, null));
    }

    private void inicial() {
        mostrarCargando(false);
        mostrar(vacio("user-round-search", "Consulta de pacientes",
                "Ingresa un DNI para ver la ficha y el historial de atenciones.", null));
    }

    private void mostrarCargando(boolean cargando) {
        errorDni.setVisible(false);
        dni.putClientProperty("JComponent.outline", null);
        dni.setEnabled(!cargando);
        buscar.setEnabled(!cargando);
        buscar.setText(cargando ? "Buscando…" : "Buscar");
        icono(buscar, cargando ? "loader-circle" : "search", true);
    }

    public void mostrarFicha(Paciente paciente, List<Registro> historial, SituacionPaciente situacion) {
        mostrarCargando(false);
        registros = List.copyOf(historial);
        JPanel ficha = panel(new BorderLayout(), SUPERFICIE);
        ficha.add(identidad(paciente, situacion), BorderLayout.NORTH);

        JPanel cuerpo = panel(new BorderLayout(), SUPERFICIE);
        JPanel encabezado = panel(new BorderLayout(), SUPERFICIE);
        encabezado.setBorder(BorderFactory.createCompoundBorder(linea(0, 0, 1, 0), margen(12, 26, 11, 26)));
        JPanel título = transparente(new FlowLayout(FlowLayout.LEFT, 7, 0));
        título.add(destacado("Historial de atenciones", 14, PETROLEO));
        título.add(insignia(Integer.toString(historial.size()), SECUNDARIO, LECTURA, BORDE));
        encabezado.add(título);
        if (!historial.isEmpty()) {
            encabezado.add(texto("Más reciente primero", 12, AYUDA), BorderLayout.EAST);
        }
        cuerpo.add(encabezado, BorderLayout.NORTH);
        cuerpo.add(historial.isEmpty()
                ? vacio("inbox", "El paciente todavía no tiene un historial",
                        "Las atenciones guardadas aparecerán aquí.", null)
                : historial());
        ficha.add(cuerpo);
        mostrar(ficha);
    }

    private JPanel identidad(Paciente paciente, SituacionPaciente situacion) {
        JPanel encabezado = panel(new GridBagLayout(), SUPERFICIE);
        encabezado.setBorder(BorderFactory.createCompoundBorder(linea(0, 0, 1, 0), margen(19, 26, 17, 26)));
        JLabel iniciales = titulo(Iniciales.de(paciente), 16, Color.WHITE);
        iniciales.setOpaque(true);
        iniciales.setBackground(PETROLEO);
        iniciales.setPreferredSize(new Dimension(47, 47));
        iniciales.setHorizontalAlignment(SwingConstants.CENTER);
        JPanel persona = transparente(new BorderLayout(11, 0));
        persona.add(iniciales, BorderLayout.WEST);
        JPanel identidad = columna(null);
        JTextArea nombre = textoLargo(paciente.getNombre() + " " + paciente.getApellidos(), 16, PETROLEO);
        nombre.setRows(2);
        nombre.setAlignmentX(LEFT_ALIGNMENT);
        identidad.add(nombre);
        if (situacion.activa()) {
            JLabel espera = situacion.enAtencion() ? insignia("En atención", INFO, INFO_FONDO, INFO_BORDE)
                    : insignia("En espera · posición " + situacion.posicion(), AVISO, AVISO_FONDO, AVISO_BORDE);
            espera.setAlignmentX(LEFT_ALIGNMENT);
            identidad.add(espera);
        }
        persona.add(identidad);

        var c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.NORTHWEST;
        c.insets = new Insets(0, 0, 0, 18);
        c.weightx = .40;
        encabezado.add(persona, c);
        c.gridx = 1;
        c.weightx = .12;
        encabezado.add(dato("DNI", paciente.getDni(), 1), c);
        c.gridx = 2;
        c.weightx = .11;
        encabezado.add(dato("EDAD", paciente.getEdad() + " años", 1), c);
        c.gridx = 3;
        c.weightx = .37;
        c.insets = new Insets(0, 0, 0, 0);
        encabezado.add(dato("DOMICILIO", paciente.getDomicilio(), 2), c);
        return encabezado;
    }

    private JPanel dato(String campo, String valor, int lineas) {
        JPanel dato = columna(null);
        dato.add(destacado(campo, 11, AYUDA));
        dato.add(Box.createVerticalStrut(6));
        JTextArea texto = textoLargo(valor, 13, PETROLEO);
        texto.setAlignmentX(LEFT_ALIGNMENT);
        texto.setRows(lineas);
        dato.add(texto);
        return dato;
    }

    private JComponent historial() {
        var modelo = new DefaultTableModel(COLUMNAS, 0) {
            @Override public boolean isCellEditable(int fila, int columna) { return false; }
        };
        for (Registro registro : registros) {
            modelo.addRow(new Object[]{FECHA.format(registro.fin()), registro.episodio().motivo().descripcion(),
                    registro.enfermedad(), registro.receta()});
        }
        tabla = new JTable(modelo);
        prepararTabla(tabla, 50);
        tabla.getAccessibleContext().setAccessibleName("Historial de atenciones");
        int[] anchos = {131, 180, 154, 115};
        int[] minimos = {101, 95, 124, 66};
        for (int i = 0; i < COLUMNAS.length; i++) {
            var columna = tabla.getColumnModel().getColumn(i);
            columna.setMinWidth(minimos[i]);
            columna.setPreferredWidth(anchos[i]);
        }
        tabla.getColumnModel().getColumn(0).setCellRenderer((t, valor, seleccion, foco, fila, columna) -> {
            JPanel celda = panel(new BorderLayout(), seleccion ? SELECCION : SUPERFICIE);
            celda.setBorder(bordeCelda(seleccion, columna));
            JPanel fecha = columna(null);
            String[] partes = valor.toString().split(" ", 2);
            fecha.add(destacado(partes[0], 12, PETROLEO));
            fecha.add(texto(partes[1], 12, SECUNDARIO));
            celda.add(fecha);
            celda.setToolTipText(valor.toString());
            return celda;
        });
        tabla.getColumnModel().getColumn(1).setCellRenderer((t, valor, seleccion, foco, fila, columna) -> {
            JPanel celda = panel(new BorderLayout(5, 0), seleccion ? SELECCION : SUPERFICIE);
            celda.setBorder(bordeCelda(seleccion, columna));
            JPanel clasificacion = transparente(new GridBagLayout());
            clasificacion.add(IndicadorTriaje.nivel(registros.get(fila).episodio().triaje(), true));
            celda.add(clasificacion, BorderLayout.WEST);
            celda.add(texto(valor.toString(), 12, TEXTO));
            celda.setToolTipText(valor.toString());
            return celda;
        });
        JScrollPane lista = scroll(tabla);
        lista.setMinimumSize(new Dimension(320, 100));
        JPanel detalle = panel(new BorderLayout(), LIENZO);
        detalle.setMinimumSize(new Dimension(254, 100));
        detalle.setPreferredSize(new Dimension(370, 300));
        detalle.setBorder(linea(0, 1, 0, 0));

        JSplitPane división = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, lista, detalle);
        división.setBorder(null);
        división.setDividerSize(1);
        división.setResizeWeight(.65);
        división.setContinuousLayout(true);
        SwingUtilities.invokeLater(() -> división.setDividerLocation(.63));
        tabla.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tabla.getSelectedRow() >= 0) {
                Registro registro = registros.get(tabla.getSelectedRow());
                seleccionado = registro.episodio().id();
                mostrarDetalle(detalle, registro);
            }
        });
        int indice = 0;
        for (int i = 0; i < registros.size(); i++) {
            if (registros.get(i).episodio().id() == seleccionado) {
                indice = i;
                break;
            }
        }
        tabla.setRowSelectionInterval(indice, indice);
        return división;
    }

    private void mostrarDetalle(JPanel destino, Registro registro) {
        JPanel datos = new PanelDesplazable(null, LIENZO);
        datos.setLayout(new BoxLayout(datos, BoxLayout.Y_AXIS));

        datos.setBorder(margen(17, 19, 20, 19));
        datos.add(dato("ATENCIÓN", FECHA.format(registro.fin()), 1));
        datos.add(Box.createVerticalStrut(14));
        JSeparator separador = new JSeparator();
        separador.setForeground(BORDE);
        separador.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        datos.add(separador);
        datos.add(Box.createVerticalStrut(13));
        datos.add(dato("Motivo", registro.episodio().motivo().descripcion(), 2));
        JPanel nivel = IndicadorTriaje.clasificacion(registro.episodio().triaje(), registro.episodio().prioridad());
        nivel.setAlignmentX(LEFT_ALIGNMENT);
        datos.add(nivel);
        datos.add(Box.createVerticalStrut(12));
        datos.add(dato("Afección médica", registro.enfermedad(), 2));
        datos.add(Box.createVerticalStrut(4));
        datos.add(texto("Receta", 12, AYUDA));
        datos.add(Box.createVerticalStrut(6));

        JTextArea receta = textoLargo(registro.receta(), 13, TEXTO);
        receta.setFocusable(true);
        receta.setToolTipText("Receta completa. Usa Ctrl+C para copiar el texto seleccionado.");
        receta.setOpaque(true);
        receta.setBackground(SUPERFICIE);
        receta.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDE, 1, true), margen(11, 11, 11, 11)));
        receta.setAlignmentX(LEFT_ALIGNMENT);
        datos.add(receta);
        JScrollPane scroll = scroll(datos);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        destino.removeAll();
        destino.add(scroll);
        destino.revalidate();
        destino.repaint();
    }

    private void mostrar(JComponent contenido) {
        resultado.removeAll();
        resultado.add(contenido);
        resultado.revalidate();
        resultado.repaint();
    }

}
