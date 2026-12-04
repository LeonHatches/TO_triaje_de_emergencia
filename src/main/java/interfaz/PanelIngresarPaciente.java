package interfaz;

import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.swing.*;
import objetos.Motivo;
import objetos.Paciente;
import objetos.Paciente.Documento;
import objetos.Paciente.TipoDocumento;
import objetos.Validacion;
import objetos.SituacionPaciente;
import static interfaz.TemaVisual.*;

public final class PanelIngresarPaciente extends JPanel {
    public enum Campo {
        NOMBRES("Nombres"), APELLIDOS("Apellidos"), NACIMIENTO("Fecha de nacimiento"), DOMICILIO("Domicilio"), MOTIVO("Motivo de atención");

        private final String etiqueta;
        Campo(String etiqueta) { this.etiqueta = etiqueta; }
    }

    public record Formulario(String nombre, String apellidos, String nacimiento, String domicilio, TipoDocumento tipo, String numero, Integer motivo) {}
    private enum Estado { INICIAL, NUEVO, REGISTRADO }
    private record Entrada(JComponent control, JLabel error) {}

    private final CampoDni dni = new CampoDni();
    private final JTextField nombres = new JTextField();
    private final JTextField apellidos = new JTextField();
    private final JTextField nacimiento = new JTextField(13);
    private final JTextField domicilio = new JTextField();
    private final JComboBox<Motivo> motivos;
    private final Map<Campo, Entrada> entradas = new EnumMap<>(Campo.class);
    private final EnumSet<Campo> revisados = EnumSet.noneOf(Campo.class);
    private final JButton buscar = boton("Buscar", "search", true);
    private final JButton cancelar = boton("Cancelar", null, false);
    private final JButton enviar = boton("Registrar paciente", "user-round-plus", true);
    private final JLabel estadoIdentidad = insignia("", SECUNDARIO, LECTURA, BORDE);
    private final JLabel tecla = insignia("Enter", SECUNDARIO, SUPERFICIE, BORDE);
    private final JLabel ayudaBuscar = texto("para buscar", 12, AYUDA);
    private final JLabel ayudaPie = texto("", 12, AYUDA);
    private final JLabel tituloDatos = destacado("Datos personales", 13, PETROLEO);
    private final JLabel tituloMotivo = destacado("Motivo de atención", 13, PETROLEO);
    private final JPanel clasificacion = panel(new BorderLayout(), LECTURA);
    private final JPanel mensajes = columna(SUPERFICIE);

    private Consumer<Formulario> guardar = formulario -> {};
    private Function<Formulario, Map<Campo, String>> validar = formulario -> Map.of();
    private Runnable alVerCola = () -> {};
    private Runnable alVerPuestos = () -> {};
    private Estado estado = Estado.INICIAL;
    private boolean ocupado;
    private boolean reconfigurando;
    private SituacionPaciente situacion = new SituacionPaciente(0, false);
    private String avisoDni;

    public PanelIngresarPaciente(List<Motivo> catalogo) {
        super(new BorderLayout());
        setBackground(LIENZO);
        add(cabecera("Admisión"), BorderLayout.NORTH);

        motivos = selectorDeMotivos(catalogo);
        motivos.getAccessibleContext().setAccessibleName("Motivo de atención");
        nacimiento.putClientProperty("JTextField.placeholderText", "dd/mm/aaaa");

        JPanel formulario = superficie(new BorderLayout());
        JPanel filas = columna(null);
        filas.add(identificacion());
        filas.add(mensajes);
        filas.add(datosPersonales());
        filas.add(motivoAtencion());
        filas.add(pie());
        formulario.add(filas);

        JPanel lienzo = new PanelDesplazable(new BorderLayout(), LIENZO);
        lienzo.setBorder(margen(32, 32, 30, 32));
        lienzo.add(formulario, BorderLayout.NORTH);
        JScrollPane desplazamiento = scroll(lienzo);
        desplazamiento.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        add(desplazamiento);

        cancelar.addActionListener(e -> limpiarFormulario());
        enviar.addActionListener(e -> enviar());
        for (var entrada : entradas.entrySet()) {
            Campo campo = entrada.getKey();
            JComponent control = entrada.getValue().control();
            control.addFocusListener(new FocusAdapter() {
                @Override public void focusLost(FocusEvent e) {
                    if (estado != Estado.INICIAL && control.isEnabled() &&
                            (!(control instanceof JTextField texto) || texto.isEditable())) {
                        revisados.add(campo);
                        actualizar();
                    }
                }
            });
            if (control instanceof JTextField texto) {
                escuchar(texto, this::actualizar);
                texto.addActionListener(e -> enviar());
            }
        }
        motivos.addActionListener(e -> {
            if (motivos.getSelectedItem() != null) revisados.add(Campo.MOTIVO);
            actualizar();
        });
        dni.selectorTipo().addActionListener(e -> limpiarAvisoDocumento());
        escuchar(dni, this::limpiarAvisoDocumento);
        limpiarFormulario();
    }

    private void limpiarAvisoDocumento() {
        if (avisoDni != null) {
            avisoDni = null;
            dni.putClientProperty("JComponent.outline", null);
            actualizar();
        }
    }

    private JPanel identificacion() {
        JPanel controles = transparente(new FlowLayout(FlowLayout.LEFT, 9, 1));
        dni.setPreferredSize(new Dimension(203, 40));
        controles.add(dni.selectorTipo());
        controles.add(dni);
        controles.add(buscar);
        controles.add(estadoIdentidad);
        controles.add(tecla);
        controles.add(ayudaBuscar);
        return seccion(destacado("Identificación", 13, PETROLEO), controles, true);
    }

    private JPanel datosPersonales() {
        JPanel controles = transparente(new GridBagLayout());
        var c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.anchor = GridBagConstraints.NORTHWEST;
        c.insets = new Insets(0, 0, 12, 12);
        c.gridx = 0;
        c.gridy = 0;
        controles.add(campo(Campo.NOMBRES, nombres, true), c);
        c.gridx = 1;
        c.insets = new Insets(0, 0, 12, 0);
        controles.add(campo(Campo.APELLIDOS, apellidos, true), c);
        c.gridx = 0;
        c.gridy = 1;
        c.gridwidth = 2;
        c.insets = new Insets(0, 0, 0, 0);
        JPanel segunda = transparente(new BorderLayout(12, 0));
        JPanel panelNacimiento = campo(Campo.NACIMIENTO, nacimiento, true);
        segunda.add(panelNacimiento, BorderLayout.WEST);
        segunda.add(campo(Campo.DOMICILIO, domicilio, true));
        controles.add(segunda, c);
        return seccion(tituloDatos, controles, true);
    }

    private JPanel motivoAtencion() {
        JPanel controles = transparente(new BorderLayout(12, 0));
        JPanel selector = campo(Campo.MOTIVO, motivos, false);
        controles.add(selector);
        JPanel apoyo = transparente(new BorderLayout());
        clasificacion.setPreferredSize(new Dimension(214, 39));
        apoyo.add(clasificacion, BorderLayout.NORTH);
        controles.add(apoyo, BorderLayout.EAST);
        return seccion(tituloMotivo, controles, true);
    }

    private JPanel seccion(JLabel etiqueta, JComponent contenido, boolean lineaInferior) {
        JPanel fila = transparente(new BorderLayout(22, 0));
        fila.setBorder(BorderFactory.createCompoundBorder(linea(0, 0, lineaInferior ? 1 : 0, 0), margen(19, 23, 19, 23)));
        JPanel nombre = transparente(new BorderLayout());
        nombre.setPreferredSize(new Dimension(180, 0));
        nombre.add(etiqueta, BorderLayout.NORTH);
        fila.add(nombre, BorderLayout.WEST);
        fila.add(contenido, BorderLayout.CENTER);
        fila.setAlignmentX(LEFT_ALIGNMENT);
        return fila;
    }

    private JPanel campo(Campo clave, JComponent control, boolean etiquetaVisible) {
        if (control instanceof JTextField texto) alturaCampo(texto);
        JPanel campo = transparente(new BorderLayout(0, 6));
        if (etiquetaVisible) {
            JLabel etiqueta = texto(clave.etiqueta, 12, SECUNDARIO);
            etiqueta.setLabelFor(control);
            campo.add(etiqueta, BorderLayout.NORTH);
        }
        JLabel error = texto("", 11, TEXTO_ERROR);
        error.setIcon(Iconos.obtener("circle-alert", 12, TEXTO_ERROR));
        error.setVisible(false);
        campo.add(control);
        campo.add(error, BorderLayout.SOUTH);
        entradas.put(clave, new Entrada(control, error));
        return campo;
    }

    private JPanel pie() {
        JPanel pie = panel(new BorderLayout(8, 0), LIENZO);
        pie.setBorder(margen(12, 23, 12, 23));
        pie.add(ayudaPie, BorderLayout.CENTER);
        JPanel acciones = transparente(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        acciones.add(cancelar);
        acciones.add(enviar);
        pie.add(acciones, BorderLayout.EAST);
        pie.setAlignmentX(LEFT_ALIGNMENT);
        return pie;
    }

    public void alBuscar(BiConsumer<TipoDocumento, String> accion) {
        buscar.addActionListener(e -> accion.accept(dni.tipo(), dni.getText()));
        dni.addActionListener(e -> {
            if (estado == Estado.INICIAL && !ocupado) accion.accept(dni.tipo(), dni.getText());
        });
    }

    public void alEnviar(Consumer<Formulario> accion) { guardar = accion; }
    public void alValidar(Function<Formulario, Map<Campo, String>> accion) { validar = accion; }
    public void alVerCola(Runnable accion) { alVerCola = accion; }
    public void alVerPuestos(Runnable accion) { alVerPuestos = accion; }

    public void prepararBusqueda() {
        limpiarFormulario(false);
        mostrarOcupado(true);
    }

    public void mostrarNuevo(Documento documento) {
        cambiarIdentidad(Estado.NUEVO, documento.numero(), "", "", "", "", new SituacionPaciente(0, false));
        nombres.requestFocusInWindow();
    }

    public void mostrarPaciente(Paciente paciente, SituacionPaciente situacion) {
        cambiarIdentidad(Estado.REGISTRADO, paciente.getDocumento().numero(), paciente.getNombre(), paciente.getApellidos(),
                Validacion.mostrarNacimiento(paciente.getFechaNacimiento()), paciente.getDomicilio(), situacion);
        if (!situacion.activa()) motivos.requestFocusInWindow();
    }

    public void mostrarSituacion(SituacionPaciente situacion) {
        if (estado == Estado.REGISTRADO) {
            this.situacion = situacion;
            actualizar();
        }
    }

    private void cambiarIdentidad(Estado siguiente, String documento, String nombre, String apellido,
                                   String fecha, String dirección, SituacionPaciente situacion) {
        reconfigurando = true;
        estado = siguiente;
        this.situacion = situacion;
        avisoDni = null;
        revisados.clear();
        dni.setText(documento);
        nombres.setText(nombre);
        apellidos.setText(apellido);
        nacimiento.setText(fecha);
        domicilio.setText(dirección);
        motivos.setSelectedIndex(-1);
        reconfigurando = false;
        actualizar();
    }

    public void limpiarFormulario() { limpiarFormulario(true); }

    private void limpiarFormulario(boolean borrarDni) {
        cambiarIdentidad(Estado.INICIAL, borrarDni ? "" : dni.getText(), "", "", "", "", new SituacionPaciente(0, false));
        if (borrarDni) {
            dni.selectorTipo().setSelectedItem(TipoDocumento.DNI);
            dni.requestFocusInWindow();
        }
    }

    public void mostrarOcupado(boolean ocupado) {
        this.ocupado = ocupado;
        actualizar();
    }

    public void mostrarErrorDni(String mensaje) {
        avisoDni = mensaje;
        dni.putClientProperty("JComponent.outline", "error");
        actualizar();
    }

    private Formulario formulario() {
        Motivo motivo = (Motivo) motivos.getSelectedItem();
        return new Formulario(nombres.getText(), apellidos.getText(), nacimiento.getText(), domicilio.getText(),
                dni.tipo(), dni.getText(), motivo == null ? null : motivo.codigo());
    }

    private void enviar() {
        if (estado == Estado.INICIAL || ocupado || situacion.activa()) return;
        revisados.addAll(EnumSet.allOf(Campo.class));
        Formulario formulario = formulario();
        actualizar();
        if (validar.apply(formulario).isEmpty()) guardar.accept(formulario);
    }

    private void actualizar() {
        if (reconfigurando) return;
        boolean inicial = estado == Estado.INICIAL;
        boolean nuevo = estado == Estado.NUEVO;
        dni.bloquear(!inicial);
        dni.selectorTipo().setEnabled(inicial && !ocupado);
        nacimiento.putClientProperty("JTextField.placeholderText", estado == Estado.REGISTRADO
                ? "Fecha pendiente" : "dd/mm/aaaa");
        dni.setEnabled(!ocupado);
        buscar.setVisible(inicial);
        buscar.setEnabled(!ocupado);
        buscar.setText(ocupado && inicial ? "Buscando…" : "Buscar");
        icono(buscar, ocupado && inicial ? "loader-circle" : "search", true);
        estadoIdentidad.setVisible(!inicial);
        estadoIdentidad.setText(nuevo ? "Paciente nuevo" : "Paciente registrado");
        estadoIdentidad.setBackground(nuevo ? LECTURA : SELECCION);
        estadoIdentidad.setForeground(nuevo ? SECUNDARIO : MARCA);
        tecla.setVisible(inicial && !ocupado);
        ayudaBuscar.setVisible(inicial && !ocupado);
        tituloDatos.setForeground(inicial ? AYUDA : PETROLEO);
        tituloMotivo.setForeground(inicial ? AYUDA : PETROLEO);

        for (JTextField campo : List.of(nombres, apellidos, nacimiento, domicilio)) {
            campo.setEditable(nuevo && !ocupado);
            campo.setEnabled(!inicial);
            campo.setBackground(nuevo ? SUPERFICIE : LECTURA);
            campo.putClientProperty("JTextField.trailingIcon", estado == Estado.REGISTRADO
                    ? Iconos.obtener("lock-keyhole", 14, AYUDA) : null);
        }
        motivos.setEnabled(!inicial && !ocupado && !situacion.activa());
        motivos.setBackground(motivos.isEnabled() ? SUPERFICIE : LECTURA);
        cancelar.setVisible(!inicial);
        cancelar.setEnabled(!ocupado);
        ayudaPie.setText(inicial ? "" : nuevo ? "Todos los campos son obligatorios."
                : nacimiento.getText().isBlank() ? "Completa la fecha de nacimiento en Pacientes."
                : "Los datos personales se muestran en modo lectura.");
        ayudaPie.setVisible(!inicial);
        enviar.setText(ocupado && !inicial ? "Guardando…" : inicial || nuevo ? "Registrar paciente" : "Agregar a la cola");
        icono(enviar, ocupado && !inicial ? "loader-circle" : inicial || nuevo ? "user-round-plus" : "list-plus", true);

        Map<Campo, String> errores = inicial || situacion.activa() ? Map.of() : validar.apply(formulario());
        enviar.setEnabled(!inicial && !ocupado && !situacion.activa() && errores.isEmpty());
        StringBuilder resumen = new StringBuilder();
        entradas.forEach((clave, entrada) -> {
            String error = revisados.contains(clave) ? errores.get(clave) : null;
            entrada.error().setText(error);
            entrada.error().setVisible(error != null);
            entrada.control().putClientProperty("JComponent.outline", error != null ? "error" : null);
            if (error != null) {
                if (!resumen.isEmpty()) resumen.append(", ");
                resumen.append(clave.etiqueta);
            }
        });
        mostrarMensajes(resumen.toString());
        mostrarClasificacion();
        revalidate();
        repaint();
    }

    private void mostrarMensajes(String resumen) {
        mensajes.removeAll();
        if (avisoDni != null) {
            mensajes.add(aviso(AvisoEnLinea.Tipo.ERROR, avisoDni, null));
        } else if (situacion.enAtencion()) {
            JButton ver = boton("Ver atenciones", null, false);
            ver.addActionListener(e -> alVerPuestos.run());
            mensajes.add(aviso(AvisoEnLinea.Tipo.ADVERTENCIA,
                    "Este paciente tiene una atención activa. Podrá volver a ingresar al finalizar.", ver));
        } else if (situacion.posicion() > 0) {
            JButton ver = boton("Ver cola", null, false);
            ver.addActionListener(e -> alVerCola.run());
            mensajes.add(aviso(AvisoEnLinea.Tipo.ADVERTENCIA, "Este paciente ya tiene una visita pendiente en la posición "
                    + situacion.posicion() + " de la cola. Podrá volver a ingresar después de ser atendido.", ver));
        } else if (!resumen.isEmpty()) {
            mensajes.add(aviso(AvisoEnLinea.Tipo.ERROR, "Revisa los campos obligatorios: " + resumen + ".", null));
        }
        mensajes.setVisible(mensajes.getComponentCount() > 0);
    }

    private JPanel aviso(AvisoEnLinea.Tipo tipo, String mensaje, JButton accion) {
        JPanel bloque = transparente(new BorderLayout());
        bloque.setBorder(margen(10, 23, 10, 23));
        bloque.add(new AvisoEnLinea(tipo, mensaje, accion));
        return bloque;
    }

    private void mostrarClasificacion() {
        clasificacion.removeAll();
        Motivo elegido = !situacion.activa() ? (Motivo) motivos.getSelectedItem() : null;
        if (elegido == null) {
            JLabel sinClasificar = texto("Nivel y prioridad", 12, AYUDA);
            sinClasificar.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createDashedBorder(BORDE_CAMPO, 3, 2), margen(0, 9, 0, 9)));
            clasificacion.add(sinClasificar);
        } else {
            JPanel datos = transparente(new FlowLayout(FlowLayout.LEFT, 5, 7));
            datos.add(IndicadorTriaje.nivel(elegido.triaje(), false));
            datos.add(texto("Prioridad", 11, AYUDA));
            datos.add(IndicadorTriaje.prioridad(elegido.prioridad()));
            clasificacion.add(datos);
        }
    }

    static JComboBox<Motivo> selectorDeMotivos(List<Motivo> catalogo) {
        var selector = new JComboBox<>(catalogo.toArray(Motivo[]::new));
        selector.setRenderer(new MotivoRenderer());
        selector.setMaximumRowCount(9);
        selector.setPreferredSize(new Dimension(355, 40));
        selector.setMinimumSize(new Dimension(170, 35));
        selector.setSelectedIndex(-1);
        selector.addActionListener(e -> selector.setToolTipText(
                selector.getSelectedItem() instanceof Motivo motivo ? motivo.descripcion() : null));
        return selector;
    }

    private static final class MotivoRenderer extends JPanel implements ListCellRenderer<Motivo> {
        @Override
        public Component getListCellRendererComponent(JList<? extends Motivo> lista, Motivo motivo,
                                                      int fila, boolean seleccionado, boolean foco) {
            removeAll();
            setLayout(new BorderLayout(6, 0));
            setBorder(margen(fila < 0 ? 0 : 5, 6, fila < 0 ? 0 : 5, 6));
            setBackground(seleccionado ? SELECCION : SUPERFICIE);
            setOpaque(fila >= 0);
            JLabel nombre = texto(motivo == null ? "Selecciona un motivo" : motivo.descripcion(), 13,
                    motivo == null ? AYUDA : TEXTO);
            add(nombre);
            if (motivo != null && fila >= 0) {
                JPanel etiquetas = transparente(new FlowLayout(FlowLayout.RIGHT, 5, 0));
                etiquetas.add(IndicadorTriaje.nivel(motivo.triaje(), true));
                etiquetas.add(IndicadorTriaje.prioridad(motivo.prioridad()));
                add(etiquetas, BorderLayout.EAST);
            }
            return this;
        }
    }
}
