package interfaz;

import java.awt.*;
import java.time.LocalDate;
import java.util.function.BiConsumer;
import javax.swing.*;
import objetos.PacienteTriaje;
import static interfaz.TemaVisual.*;

public final class AtencionPaciente extends JPanel {
    private final JTextField afeccion = new JTextField(26);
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
            if (recetaInvalida && !receta.getText().isBlank()) mostrarValidacion(afeccionInvalida, false);
        });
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
        JPanel campos = transparente(new BorderLayout(0, 15));
        campos.setBorder(margen(23, 31, 16, 31));
        JPanel superior = columna(null);
        superior.add(destacado("REGISTRO DE ATENCIÓN", 11, AYUDA));
        superior.add(Box.createVerticalStrut(13));
        superior.add(validacion);
        validacion.setVisible(false);
        JPanel datos = transparente(new BorderLayout(0, 6));
        JLabel nombre = texto("Afección médica", 12, SECUNDARIO);
        nombre.setLabelFor(afeccion);
        datos.add(nombre, BorderLayout.NORTH);
        afeccion.putClientProperty("JTextField.placeholderText", "Diagnóstico o afección identificada");
        alturaCampo(afeccion);
        datos.add(afeccion);
        datos.add(errorAfeccion, BorderLayout.SOUTH);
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
        receta.setWrapStyleWord(true);
        receta.setBorder(margen(10, 11, 10, 11));
        recetaScroll.setBorder(UIManager.getBorder("ScrollPane.border"));
        recetaPanel.add(recetaScroll);
        recetaPanel.add(errorReceta, BorderLayout.SOUTH);
        campos.add(recetaPanel);
        formulario.add(campos);

        JPanel pie = panel(new BorderLayout(8, 0), SUPERFICIE);
        pie.setBorder(BorderFactory.createCompoundBorder(linea(1, 0, 0, 0), margen(12, 23, 12, 23)));
        JTextArea nota = textoLargo("Al guardar, la visita pasa a Atendido y se libera el puesto.", 11, AYUDA);
        nota.setRows(2);
        pie.add(nota);
        JPanel acciones = transparente(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        acciones.add(cancelar);
        acciones.add(guardar);
        pie.add(acciones, BorderLayout.EAST);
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
        afeccionInvalida = faltaAfeccion;
        recetaInvalida = faltaReceta;
        errorAfeccion.setVisible(faltaAfeccion);
        errorReceta.setVisible(faltaReceta);
        afeccion.putClientProperty("JComponent.outline", faltaAfeccion ? "error" : null);
        recetaScroll.putClientProperty("JComponent.outline", faltaReceta ? "error" : null);
        validacion.removeAll();
        if (faltaAfeccion || faltaReceta) {
            String campos = faltaAfeccion && faltaReceta ? "Afección médica y Receta" : faltaAfeccion ? "Afección médica" : "Receta";
            validacion.setBorder(margen(0, 0, 12, 0));
            validacion.add(new AvisoEnLinea(AvisoEnLinea.Tipo.ERROR, "Completa los campos obligatorios: " + campos + ".", null));
        }
        validacion.setVisible(faltaAfeccion || faltaReceta);
        revalidate();
        repaint();
    }

    public void alGuardar(BiConsumer<String, String> accion) {
        guardar.addActionListener(evento -> accion.accept(afeccion.getText(), receta.getText()));
    }

    public void alRetroceder(Runnable accion) {
        volver.addActionListener(e -> accion.run());
        cancelar.addActionListener(e -> accion.run());
    }

    public void mostrarGuardando(boolean guardando) {
        guardar.setEnabled(!guardando);
        cancelar.setEnabled(!guardando);
        volver.setEnabled(!guardando);
        afeccion.setEditable(!guardando);
        receta.setEditable(!guardando);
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
