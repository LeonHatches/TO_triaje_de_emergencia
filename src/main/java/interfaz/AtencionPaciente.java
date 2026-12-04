package interfaz;

import java.awt.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import javax.swing.*;
import excepciones.OperacionInvalidaException;
import objetos.Diagnostico;
import objetos.PacienteTriaje;
import objetos.Registro;
import static interfaz.TemaVisual.*;

public final class AtencionPaciente extends JPanel {
    private final JTextField afeccion = new JTextField(26);
    private final DefaultListModel<Diagnostico> diagnosticos = new DefaultListModel<>();
    private final JList<Diagnostico> listaDiagnosticos = new JList<>(diagnosticos);
    private final JButton agregar = boton("Agregar", "list-plus", false);
    private final JButton editar = boton("Guardar cambio", null, false);
    private final JButton eliminar = boton("Eliminar", null, false);
    private final JTextArea receta = new AreaReceta();
    private final JLabel contador = texto("0 caracteres", 11, AYUDA);
    private final JLabel errorAfeccion = etiquetaError();
    private final JLabel errorReceta = etiquetaError();
    private final JPanel validacion = transparente(new BorderLayout());
    private final JButton guardar = boton("Guardar atención", "save", true);
    private final JButton cancelar = boton("Volver a puestos", null, false);
    private final JButton volver = boton("", "arrow-left", false);
    private final JScrollPane recetaScroll = scroll(receta);
    private boolean afeccionInvalida;
    private boolean recetaInvalida;
    private boolean guardando;

    public AtencionPaciente(PacienteTriaje episodio, int puesto, LocalDate fechaAtencion) {
        super(new BorderLayout());
        setBackground(LIENZO);
        JPanel cabecera = cabecera("Atención del paciente", texto("Puesto " + puesto + " · Visita " + episodio.id(), 13, AYUDA));
        volver.setToolTipText("Volver a puestos");
        volver.getAccessibleContext().setAccessibleName("Volver a puestos");
        cabecera.add(volver, BorderLayout.WEST);
        add(cabecera, BorderLayout.NORTH);

        JPanel cuerpo = panel(new BorderLayout(), LIENZO);
        JPanel resumenAnclado = new PanelDesplazable(new BorderLayout(), SUPERFICIE);
        resumenAnclado.add(resumen(episodio, fechaAtencion), BorderLayout.NORTH);
        JScrollPane resumen = scroll(resumenAnclado);
        resumen.setPreferredSize(new Dimension(304, 0));
        resumen.setBorder(linea(0, 0, 0, 1));
        resumen.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        cuerpo.add(resumen, BorderLayout.WEST);
        cuerpo.add(formulario());
        add(cuerpo);

        escuchar(afeccion, () -> {
            if (afeccionInvalida && !afeccion.getText().isBlank()) mostrarValidacion(false, recetaInvalida);
        });
        escuchar(receta, () -> {
            int tamaño = receta.getText().length();
            contador.setText(tamaño + (tamaño == 1 ? " carácter" : " caracteres"));
            if (recetaInvalida && !receta.getText().isBlank()) {
                mostrarValidacion(afeccionInvalida, false, errorAfeccion.getText());
            }
        });
        agregar.addActionListener(e -> guardarDiagnostico(false));
        afeccion.addActionListener(e -> guardarDiagnostico(listaDiagnosticos.getSelectedIndex() >= 0));
        editar.addActionListener(e -> guardarDiagnostico(true));
        eliminar.addActionListener(e -> {
            int seleccionado = listaDiagnosticos.getSelectedIndex();
            if (seleccionado < 0) return;
            diagnosticos.remove(seleccionado);
            limpiarEditor();
            mostrarValidacion(false, recetaInvalida);
        });
        listaDiagnosticos.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                var seleccionado = listaDiagnosticos.getSelectedValue();
                afeccion.setText(seleccionado == null ? "" : seleccionado.descripcion());
                actualizarAcciones();
            }
        });
        actualizarAcciones();
    }

    private JPanel resumen(PacienteTriaje visita, LocalDate fechaAtencion) {
        var paciente = visita.paciente();
        JPanel resumen = columna(SUPERFICIE);
        JPanel identidad = transparente(new BorderLayout(12, 0));
        JLabel avatar = titulo(Iniciales.de(paciente), 16, Color.WHITE);
        avatar.setOpaque(true);
        avatar.setBackground(PETROLEO);
        avatar.setPreferredSize(new Dimension(47, 46));
        avatar.setHorizontalAlignment(SwingConstants.CENTER);
        JPanel nombre = columna(null);
        JTextArea persona = textoLargo(paciente.getNombre() + " " + paciente.getApellidos(), 15, PETROLEO);
        persona.setRows(2);
        nombre.add(persona);
        nombre.add(texto(paciente.getDocumento().toString(), 12, AYUDA));
        JPanel figura = transparente(new BorderLayout());
        figura.add(avatar, BorderLayout.NORTH);
        identidad.add(figura, BorderLayout.WEST);
        identidad.add(nombre);
        resumen.add(seccion(identidad));

        JPanel datos = transparente(new BorderLayout(12, 0));
        var edad = paciente.edadEn(fechaAtencion);
        datos.add(dato("Edad al iniciar", edad.isPresent() ? edad.getAsInt() + " años" : "Fecha pendiente", 1), BorderLayout.WEST);
        datos.add(dato("Domicilio", paciente.getDomicilio(), 2));
        resumen.add(seccion(datos));

        JPanel motivo = columna(null);
        motivo.add(destacado("MOTIVO DE ATENCIÓN", 11, AYUDA));
        motivo.add(Box.createVerticalStrut(7));
        JTextArea descripcion = textoLargo(visita.motivo().descripcion(), 14, PETROLEO);
        descripcion.setRows(2);
        motivo.add(descripcion);
        motivo.add(Box.createVerticalStrut(6));
        JPanel distintivos = IndicadorTriaje.clasificacion(visita.triaje(), visita.prioridad());
        distintivos.setAlignmentX(LEFT_ALIGNMENT);
        motivo.add(distintivos);
        motivo.add(Box.createVerticalStrut(18));
        motivo.add(filaValor("Llegada", texto(FECHA.format(visita.llegada()), 12, PETROLEO)));
        motivo.add(Box.createVerticalStrut(9));
        motivo.add(filaValor("Estado", insignia("En atención", INFO, INFO_FONDO, INFO_BORDE)));
        JPanel visitaPanel = seccion(motivo);
        visitaPanel.setBorder(margen(20, 21, 20, 21));
        resumen.add(visitaPanel);
        return resumen;
    }

    private JPanel seccion(JComponent contenido) {
        JPanel bloque = panel(new BorderLayout(), SUPERFICIE);
        bloque.setBorder(BorderFactory.createCompoundBorder(linea(0, 0, 1, 0), margen(19, 21, 18, 21)));
        bloque.setAlignmentX(LEFT_ALIGNMENT);
        bloque.add(contenido);
        return bloque;
    }

    private JPanel dato(String etiqueta, String valor, int lineas) {
        JPanel bloque = columna(null);
        bloque.add(texto(etiqueta, 12, AYUDA));
        bloque.add(Box.createVerticalStrut(4));
        JTextArea texto = textoLargo(valor, 13, PETROLEO);
        texto.setRows(lineas);
        bloque.add(texto);
        return bloque;
    }

    private JPanel filaValor(String etiqueta, JLabel valor) {
        JPanel fila = transparente(new BorderLayout());
        fila.setAlignmentX(LEFT_ALIGNMENT);
        fila.add(texto(etiqueta, 12, AYUDA), BorderLayout.WEST);
        fila.add(valor, BorderLayout.EAST);
        return fila;
    }

    private JPanel formulario() {
        JPanel formulario = panel(new BorderLayout(), LIENZO);
        JPanel campos = new PanelDesplazable(new BorderLayout(0, 15), LIENZO);
        campos.setBorder(margen(23, 31, 16, 31));
        JPanel superior = columna(null);
        superior.add(destacado("REGISTRO DE ATENCIÓN", 11, AYUDA));
        superior.add(Box.createVerticalStrut(13));
        superior.add(validacion);
        validacion.setVisible(false);
        JPanel datos = transparente(new BorderLayout(0, 6));
        JLabel nombre = texto("Diagnósticos de esta atención", 12, SECUNDARIO);
        nombre.setLabelFor(afeccion);
        datos.add(nombre, BorderLayout.NORTH);
        afeccion.putClientProperty("JTextField.placeholderText", "Escribe un diagnóstico y agrégalo a la lista");
        afeccion.getAccessibleContext().setAccessibleName("Descripción del diagnóstico");
        alturaCampo(afeccion);
        JPanel editor = transparente(new BorderLayout(8, 0));
        editor.add(afeccion);
        editor.add(agregar, BorderLayout.EAST);
        JPanel listado = transparente(new BorderLayout(0, 7));
        listado.add(editor, BorderLayout.NORTH);
        listaDiagnosticos.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listaDiagnosticos.setVisibleRowCount(3);
        listaDiagnosticos.getAccessibleContext().setAccessibleName("Diagnósticos de la atención");
        listaDiagnosticos.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> lista, Object valor, int indice,
                                                         boolean seleccionado, boolean foco) {
                JLabel celda = (JLabel) super.getListCellRendererComponent(lista, valor, indice, seleccionado, foco);
                celda.setText((indice + 1) + ". " + ((Diagnostico) valor).descripcion());
                celda.putClientProperty("html.disable", true);
                celda.setToolTipText(((Diagnostico) valor).descripcion());
                celda.setFont(afeccion.getFont());
                celda.setBorder(margen(7, 10, 7, 10));
                return celda;
            }
        });
        var diagnosticosScroll = scroll(listaDiagnosticos);
        diagnosticosScroll.setBorder(UIManager.getBorder("ScrollPane.border"));
        diagnosticosScroll.setPreferredSize(new Dimension(0, 112));
        listado.add(diagnosticosScroll);
        JPanel accionesDiagnosticos = transparente(new FlowLayout(FlowLayout.LEFT, 6, 0));
        accionesDiagnosticos.add(editar);
        accionesDiagnosticos.add(eliminar);
        JPanel pieDiagnosticos = transparente(new BorderLayout(0, 6));
        pieDiagnosticos.add(accionesDiagnosticos, BorderLayout.NORTH);
        pieDiagnosticos.add(errorAfeccion, BorderLayout.SOUTH);
        listado.add(pieDiagnosticos, BorderLayout.SOUTH);
        datos.add(listado);
        datos.setAlignmentX(LEFT_ALIGNMENT);
        superior.add(datos);
        campos.add(superior, BorderLayout.NORTH);

        JPanel recetaPanel = transparente(new BorderLayout(0, 6));
        JPanel encabezado = transparente(new BorderLayout());
        JLabel instructivo = texto("Receta", 12, SECUNDARIO);
        instructivo.setLabelFor(receta);
        encabezado.add(instructivo, BorderLayout.WEST);
        encabezado.add(contador, BorderLayout.EAST);
        recetaPanel.add(encabezado, BorderLayout.NORTH);
        receta.setLineWrap(true);
        receta.getAccessibleContext().setAccessibleName("Receta de la atención");
        receta.setWrapStyleWord(true);
        receta.setBorder(margen(10, 11, 10, 11));
        recetaScroll.setBorder(UIManager.getBorder("ScrollPane.border"));
        recetaPanel.add(recetaScroll);
        recetaPanel.add(errorReceta, BorderLayout.SOUTH);
        campos.add(recetaPanel);
        var camposScroll = scroll(campos);
        camposScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        formulario.add(camposScroll);

        JPanel pie = panel(new BorderLayout(0, 8), SUPERFICIE);
        pie.setBorder(BorderFactory.createCompoundBorder(linea(1, 0, 0, 0), margen(12, 23, 12, 23)));
        JTextArea nota = textoLargo("Al guardar, la visita pasa a Atendido y se libera el puesto.", 11, AYUDA);
        nota.setRows(2);
        pie.add(nota, BorderLayout.NORTH);
        JPanel acciones = transparente(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        acciones.add(cancelar);
        acciones.add(guardar);
        pie.add(acciones, BorderLayout.SOUTH);
        formulario.add(pie, BorderLayout.SOUTH);
        return formulario;
    }

    private static JLabel etiquetaError() {
        JLabel error = texto("Campo obligatorio", 12, TEXTO_ERROR);
        error.setIcon(Iconos.obtener("circle-alert", 13, TEXTO_ERROR));
        error.setVisible(false);
        return error;
    }

    public void mostrarValidacion(boolean faltaAfeccion, boolean faltaReceta) {
        mostrarValidacion(faltaAfeccion, faltaReceta, "Agrega al menos un diagnóstico.");
    }

    private void mostrarValidacion(boolean faltaAfeccion, boolean faltaReceta, String mensajeDiagnosticos) {
        afeccionInvalida = faltaAfeccion;
        recetaInvalida = faltaReceta;
        errorAfeccion.setText(mensajeDiagnosticos);
        errorAfeccion.setVisible(faltaAfeccion);
        errorReceta.setVisible(faltaReceta);
        afeccion.putClientProperty("JComponent.outline", faltaAfeccion ? "error" : null);
        recetaScroll.putClientProperty("JComponent.outline", faltaReceta ? "error" : null);
        validacion.removeAll();
        if (faltaAfeccion || faltaReceta) {
            validacion.setBorder(margen(0, 0, 12, 0));
            String mensaje = faltaAfeccion ? mensajeDiagnosticos : "Completa la receta de la atención.";
            if (faltaAfeccion && faltaReceta) mensaje += " Completa también la receta.";
            validacion.add(new AvisoEnLinea(AvisoEnLinea.Tipo.ERROR, mensaje, null));
        }
        validacion.setVisible(faltaAfeccion || faltaReceta);
        revalidate();
        repaint();
    }

    private List<Diagnostico> diagnosticos() {
        return List.copyOf(Collections.list(diagnosticos.elements()));
    }

    private void guardarDiagnostico(boolean reemplazar) {
        int seleccionado = listaDiagnosticos.getSelectedIndex();
        if (guardando || reemplazar && seleccionado < 0) return;
        try {
            var nuevo = new Diagnostico(afeccion.getText());
            var propuestos = new ArrayList<>(diagnosticos());
            if (reemplazar) propuestos.set(seleccionado, nuevo);
            else propuestos.add(nuevo);
            Registro.validarDiagnosticos(propuestos);
            if (reemplazar) diagnosticos.set(seleccionado, nuevo);
            else diagnosticos.addElement(nuevo);
            limpiarEditor();
            mostrarValidacion(false, recetaInvalida);
        } catch (OperacionInvalidaException ex) {
            mostrarValidacion(true, recetaInvalida, ex.getMessage());
        }
    }

    private void limpiarEditor() {
        listaDiagnosticos.clearSelection();
        afeccion.setText("");
        actualizarAcciones();
        afeccion.requestFocusInWindow();
    }

    private void actualizarAcciones() {
        boolean seleccionado = listaDiagnosticos.getSelectedIndex() >= 0;
        agregar.setEnabled(!guardando);
        editar.setEnabled(!guardando && seleccionado);
        eliminar.setEnabled(!guardando && seleccionado);
    }

    public void alGuardar(BiConsumer<List<Diagnostico>, String> accion) {
        guardar.addActionListener(evento -> {
            var seleccionado = listaDiagnosticos.getSelectedValue();
            boolean borrador = seleccionado == null ? !afeccion.getText().isBlank()
                    : !afeccion.getText().equals(seleccionado.descripcion());
            if (borrador) {
                mostrarValidacion(true, receta.getText().isBlank(), seleccionado == null
                        ? "Agrega el diagnóstico escrito antes de guardar la atención."
                        : "Guarda el cambio del diagnóstico antes de guardar la atención.");
                return;
            }
            accion.accept(diagnosticos(), receta.getText());
        });
    }

    public void alRetroceder(Runnable accion) {
        volver.addActionListener(e -> accion.run());
        cancelar.addActionListener(e -> accion.run());
    }

    public void mostrarGuardando(boolean guardando) {
        this.guardando = guardando;
        guardar.setEnabled(!guardando);
        cancelar.setEnabled(!guardando);
        volver.setEnabled(!guardando);
        afeccion.setEditable(!guardando);
        listaDiagnosticos.setEnabled(!guardando);
        receta.setEditable(!guardando);
        actualizarAcciones();
        guardar.setText(guardando ? "Guardando…" : "Guardar atención");
        icono(guardar, guardando ? "loader-circle" : "save", true);
    }
    private static final class AreaReceta extends JTextArea {
        AreaReceta() { super(7, 22); }

        @Override
        protected void paintComponent(Graphics grafico) {
            super.paintComponent(grafico);
            if (getDocument().getLength() > 0) return;
            Graphics2D g = (Graphics2D) grafico.create();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(AYUDA);
            Insets borde = getInsets();
            g.drawString("Medicamento, dosis, frecuencia, duración e indicaciones",
                    borde.left, borde.top + g.getFontMetrics().getAscent());
            g.dispose();
        }
    }
}
