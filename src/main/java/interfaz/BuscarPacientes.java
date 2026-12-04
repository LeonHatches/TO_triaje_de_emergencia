package interfaz;

import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.time.LocalDate;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import objetos.DatosClinicos;
import objetos.Diagnostico;
import objetos.Paciente;
import objetos.Paciente.TipoDocumento;
import objetos.Validacion;
import objetos.SituacionPaciente;
import objetos.Registro;
import objetos.Reevaluacion;
import servicio.ServicioPacientes.Ficha;
import static interfaz.TemaVisual.*;

public final class BuscarPacientes extends JPanel {
    private static final String[] COLUMNAS = {"FECHA Y HORA", "MOTIVO", "DIAGNÓSTICOS", "RECETA"};
    private final CampoDni dni = new CampoDni();
    private final JButton buscar = boton("Buscar", "search", true);
    private final JLabel errorDni = texto("", 12, TEXTO_ERROR);
    private final JPanel resultado = panel(new BorderLayout(), LIENZO);
    private List<Registro> registros = List.of();
    private JTable tabla;
    private long seleccionado = -1;
    private Consumer<Ficha> alEditar = ficha -> {};
    private Consumer<Paciente> alCompletarNacimiento = paciente -> {};
    private Consumer<Ficha> alExportar = ficha -> {};
    private Consumer<Registro> alConstancia = registro -> {};

    public BuscarPacientes() {
        super(new BorderLayout());
        setBackground(LIENZO);
        dni.setPreferredSize(new Dimension(222, 38));
        errorDni.setIcon(Iconos.obtener("circle-alert", 14, TEXTO_ERROR));
        errorDni.setVisible(false);
        add(cabecera("Pacientes", dni.selectorTipo(), dni, buscar, errorDni), BorderLayout.NORTH);
        add(resultado);
        inicial();
        escuchar(dni, () -> {
            errorDni.setVisible(false);
            dni.putClientProperty("JComponent.outline", null);
        });
    }

    public void alBuscar(BiConsumer<TipoDocumento, String> consultar) {
        buscar.addActionListener(evento -> consultar.accept(dni.tipo(), dni.getText()));
        dni.addActionListener(evento -> {
            if (buscar.isEnabled()) consultar.accept(dni.tipo(), dni.getText());
        });
    }

    public void alCompletarNacimiento(Consumer<Paciente> accion) { alCompletarNacimiento = accion; }

    public Optional<String> pedirNacimiento() {
        var campo = new JTextField(15);
        campo.putClientProperty("JTextField.placeholderText", "dd/mm/aaaa");
        var formulario = columna(null);
        formulario.add(texto("Fecha de nacimiento · dd/mm/aaaa", 13, TEXTO));
        formulario.add(campo);
        if (JOptionPane.showConfirmDialog(this, formulario, "Completar fecha de nacimiento",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return Optional.empty();
        }
        return Optional.of(campo.getText());
    }

    public void alEditar(Consumer<Ficha> accion) { alEditar = accion; }
    public void alExportar(Consumer<Ficha> accion) { alExportar = accion; }
    public void alConstancia(Consumer<Registro> accion) { alConstancia = accion; }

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
                "Verifica el documento o ingresa a Admisión para registrar al paciente.", null));
    }

    public void mostrarErrorConsulta(String mensaje) {
        mostrarCargando(false);
        mostrar(vacio("circle-alert", "No se pudo consultar al paciente", mensaje, null));
    }

    private void inicial() {
        mostrarCargando(false);
        mostrar(vacio("user-round-search", "Consulta de pacientes",
                "Ingresa un documento para ver la ficha y el historial de atenciones.", null));
    }

    private void mostrarCargando(boolean cargando) {
        errorDni.setVisible(false);
        dni.putClientProperty("JComponent.outline", null);
        dni.setEnabled(!cargando);
        dni.selectorTipo().setEnabled(!cargando);
        buscar.setEnabled(!cargando);
        buscar.setText(cargando ? "Buscando…" : "Buscar");
        icono(buscar, cargando ? "loader-circle" : "search", true);
    }

    public void mostrarFicha(Ficha expediente, SituacionPaciente situacion, LocalDate hoy) {
        mostrarCargando(false);
        registros = expediente.historial();
        JPanel ficha = panel(new BorderLayout(), SUPERFICIE);
        ficha.add(identidad(expediente.paciente(), situacion, hoy), BorderLayout.NORTH);

        JPanel cuerpo = panel(new BorderLayout(), SUPERFICIE);
        JPanel encabezado = panel(new BorderLayout(), SUPERFICIE);
        encabezado.setBorder(BorderFactory.createCompoundBorder(linea(0, 0, 1, 0), margen(12, 26, 11, 26)));
        JPanel título = transparente(new FlowLayout(FlowLayout.LEFT, 7, 0));
        título.add(destacado("Historial de atenciones", 14, PETROLEO));
        título.add(insignia(Integer.toString(registros.size()), SECUNDARIO, LECTURA, BORDE));
        encabezado.add(título);
        var acciones = transparente(new FlowLayout(FlowLayout.RIGHT, 7, 0));
        var editar = boton("Datos clínicos", null, false);
        editar.addActionListener(e -> alEditar.accept(expediente));
        acciones.add(editar);
        if (expediente.paciente().getFechaNacimiento() == null) {
            var completar = boton("Completar nacimiento", null, false);
            completar.addActionListener(e -> alCompletarNacimiento.accept(expediente.paciente()));
            acciones.add(completar);
        }
        var cambios = boton("Reevaluaciones", null, false);
        cambios.addActionListener(e -> mostrarReevaluaciones(expediente.reevaluaciones()));
        acciones.add(cambios);
        var pdf = boton("Expediente PDF", "save", false);
        pdf.addActionListener(e -> alExportar.accept(expediente));
        acciones.add(pdf);
        encabezado.add(acciones, BorderLayout.EAST);
        cuerpo.add(encabezado, BorderLayout.NORTH);
        cuerpo.add(registros.isEmpty()
                ? vacio("inbox", "El paciente todavía no tiene un historial",
                        "Las atenciones guardadas aparecerán aquí.", null)
                : historial());
        ficha.add(cuerpo);
        mostrar(ficha);
    }

    public Optional<DatosClinicos> pedirDatosClinicos(DatosClinicos actuales) {
        var antecedentes = editable(actuales.antecedentes());
        var alergias = editable(actuales.alergias());
        var medicamentos = editable(actuales.medicamentos());
        var formulario = transparente(new GridLayout(0, 1, 0, 9));
        formulario.add(campoClinico("Antecedentes médicos", antecedentes));
        formulario.add(campoClinico("Alergias", alergias));
        formulario.add(campoClinico("Medicamentos habituales", medicamentos));
        int decision = JOptionPane.showOptionDialog(this, formulario, "Datos clínicos", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, new String[]{"Guardar", "Cancelar"}, "Guardar");
        return decision == 0 ? Optional.of(new DatosClinicos(antecedentes.getText(), alergias.getText(),
                medicamentos.getText())) : Optional.empty();
    }

    private static JTextArea editable(String valor) {
        var campo = new JTextArea(valor, 3, 38);
        campo.setLineWrap(true);
        campo.setWrapStyleWord(true);
        return campo;
    }

    private JPanel campoClinico(String etiqueta, JTextArea campo) {
        var bloque = transparente(new BorderLayout(0, 4));
        var nombre = texto(etiqueta, 13, TEXTO);
        nombre.setLabelFor(campo);
        bloque.add(nombre, BorderLayout.NORTH);
        bloque.add(new JScrollPane(campo));
        return bloque;
    }

    private void mostrarReevaluaciones(List<Reevaluacion> cambios) {
        if (cambios.isEmpty()) {
            Dialogos.informar(this, "El paciente aún no tiene reevaluaciones registradas.");
            return;
        }
        var episodios = cambios.stream().map(Reevaluacion::episodioId).distinct().sorted().toList();
        var selector = new JComboBox<String>();
        selector.addItem("Todos los episodios");
        for (long id : episodios) selector.addItem("Visita " + id);
        var detalle = editable("");
        detalle.setEditable(false);
        detalle.setRows(13);
        selector.addActionListener(e -> actualizarReevaluaciones(detalle, cambios,
                selector.getSelectedIndex() == 0 ? null : episodios.get(selector.getSelectedIndex() - 1)));
        actualizarReevaluaciones(detalle, cambios, null);
        var panel = transparente(new BorderLayout(0, 8));
        panel.add(selector, BorderLayout.NORTH);
        panel.add(new JScrollPane(detalle));
        JOptionPane.showMessageDialog(this, panel, "Reevaluaciones del paciente", JOptionPane.PLAIN_MESSAGE);
    }

    private void actualizarReevaluaciones(JTextArea detalle, List<Reevaluacion> cambios, Long episodio) {
        var texto = new StringBuilder();
        for (var cambio : cambios) {
            if (episodio != null && cambio.episodioId() != episodio) continue;
            texto.append("Visita ").append(cambio.episodioId()).append(" · ").append(FECHA.format(cambio.fecha()))
                    .append("\nT").append(cambio.nivelAnterior()).append(" / P").append(cambio.prioridadAnterior())
                    .append(" → T").append(cambio.nivelNuevo()).append(" / P").append(cambio.prioridadNueva())
                    .append("\n").append(cambio.motivo()).append("\n\n");
        }
        detalle.setText(texto.toString().stripTrailing());
        detalle.setCaretPosition(0);
    }

    public Optional<Path> elegirDestinoPdf(String nombre) {
        var selector = new JFileChooser();
        selector.setDialogTitle("Guardar documento PDF");
        selector.setFileFilter(new FileNameExtensionFilter("Documento PDF", "pdf"));
        selector.setSelectedFile(new File(nombre));
        if (selector.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return Optional.empty();
        Path destino = selector.getSelectedFile().toPath();
        if (!destino.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            destino = destino.resolveSibling(destino.getFileName() + ".pdf");
        }
        if (Files.exists(destino) && JOptionPane.showConfirmDialog(this, "¿Reemplazar el archivo seleccionado?",
                "Guardar documento PDF", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return Optional.empty();
        }
        return Optional.of(destino);
    }

    private JPanel identidad(Paciente paciente, SituacionPaciente situacion, LocalDate hoy) {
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
        encabezado.add(dato(paciente.getDocumento().tipo().toString(), paciente.getDocumento().numero(), 1), c);
        c.gridx = 2;
        c.weightx = .11;
        var edad = paciente.edadEn(hoy);
        String valorEdad = edad.isPresent() ? edad.getAsInt() + " años" : "Fecha pendiente";
        String nacimiento = Validacion.mostrarNacimiento(paciente.getFechaNacimiento());
        encabezado.add(dato("EDAD / NACIMIENTO", edad.isPresent() ? valorEdad + "\n" + nacimiento : valorEdad, 2), c);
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
                    registro.diagnosticos().stream().map(Diagnostico::descripcion).collect(java.util.stream.Collectors.joining("; ")),
                    registro.receta()});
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
        división.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent evento) {
                if (división.getWidth() > 0) {
                    división.setDividerLocation(.60);
                    división.removeComponentListener(this);
                }
            }
        });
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
        datos.add(dato("VISITA " + registro.episodio().id(), FECHA.format(registro.fin()), 1));
        datos.add(dato("Llegada", FECHA.format(registro.episodio().llegada()), 1));
        datos.add(dato("Inicio de atención", FECHA.format(registro.inicio()), 1));
        var constancia = boton("Constancia PDF", "save", false);
        constancia.setAlignmentX(LEFT_ALIGNMENT);
        constancia.addActionListener(e -> alConstancia.accept(registro));
        datos.add(Box.createVerticalStrut(8));
        datos.add(constancia);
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
        datos.add(destacado("DIAGNÓSTICOS DE LA ATENCIÓN", 11, AYUDA));
        datos.add(Box.createVerticalStrut(6));
        int orden = 1;
        for (Diagnostico diagnostico : registro.diagnosticos()) {
            var descripcion = new TextoDiagnostico(orden++ + ". " + diagnostico.descripcion());
            descripcion.setToolTipText(diagnostico.descripcion());
            datos.add(descripcion);
            datos.add(Box.createVerticalStrut(8));
        }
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

    /** Ajusta la altura al ancho del detalle para que BoxLayout no recorte diagnósticos largos. */
    private static final class TextoDiagnostico extends JTextArea {
        TextoDiagnostico(String texto) {
            super(texto);
            setEditable(false);
            setOpaque(false);
            setBorder(null);
            setMargin(new Insets(0, 0, 0, 0));
            setAlignmentX(LEFT_ALIGNMENT);
            setLineWrap(true);
            setWrapStyleWord(true);
            setFont(getFont().deriveFont(13f));
            setForeground(PETROLEO);
        }

        @Override
        public Dimension getPreferredSize() {
            if (getParent() == null || getParent().getWidth() == 0 || getUI() == null) return super.getPreferredSize();
            Insets margen = getParent().getInsets();
            int ancho = Math.max(1, getParent().getWidth() - margen.left - margen.right);
            var vista = getUI().getRootView(this);
            vista.setSize(ancho, Integer.MAX_VALUE);
            return new Dimension(ancho, (int) Math.ceil(vista.getPreferredSpan(javax.swing.text.View.Y_AXIS)));
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }
    }

    private void mostrar(JComponent contenido) {
        resultado.removeAll();
        resultado.add(contenido);
        resultado.revalidate();
        resultado.repaint();
    }

}
