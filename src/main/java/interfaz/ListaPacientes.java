package interfaz;

import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableCellRenderer;
import objetos.PacienteTriaje;
import static interfaz.TemaVisual.*;

public final class ListaPacientes extends JPanel {
    private static final String[] COLUMNAS = {"ORDEN", "PACIENTE", "MOTIVO DE ATENCIÓN", "TRIAJE", "PRIORIDAD", "LLEGADA", "ESPERA"};
    private final JLabel cantidad = texto("Sin pacientes", 12, AYUDA);
    private final JButton atender = boton("Atender al primero", "stethoscope", true);
    private final JButton reevaluar = boton("Reevaluar", null, false);
    private final JButton irAdmision = boton("Ir a Admisión", null, false);
    private List<PacienteTriaje> episodios = List.of();
    private final JTable tabla = new JTable(new ModeloCola());
    private final JPanel aviso = transparente(new BorderLayout());
    private final JPanel vacio;
    private boolean abriendo;
    private boolean reevaluando;
    private LocalDateTime ahora;
    private List<Integer> intervalos = List.of(0, 0, 0, 0, 0);

    public ListaPacientes() {
        super(new BorderLayout());
        setBackground(SUPERFICIE);

        JPanel cabecera = cabecera("Cola de espera", cantidad);
        JPanel acciones = transparente(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        acciones.add(reevaluar);
        acciones.add(atender);
        cabecera.add(acciones, BorderLayout.EAST);
        JPanel superior = panel(new BorderLayout(), SUPERFICIE);
        superior.add(cabecera, BorderLayout.NORTH);
        superior.add(aviso);
        aviso.setVisible(false);
        add(superior, BorderLayout.NORTH);

        prepararTabla(tabla, 65);
        tabla.getAccessibleContext().setAccessibleName("Pacientes en espera ordenados por prioridad");
        configurarColumnas();
        tabla.getSelectionModel().addListSelectionListener(e -> actualizarBoton());
        tabla.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { alturaPrimeraFila(); }
        });
        JScrollPane desplazamiento = scroll(tabla);
        JPanel cuerpo = panel(null, SUPERFICIE);
        cuerpo.setLayout(new OverlayLayout(cuerpo));
        vacio = vacio("inbox", "No hay pacientes en espera",
                "Los pacientes admitidos aparecerán aquí ordenados por prioridad.", irAdmision);
        vacio.setBorder(margen(35, 0, 0, 0));
        vacio.setAlignmentX(.5f);
        vacio.setAlignmentY(.5f);
        desplazamiento.setAlignmentX(.5f);
        desplazamiento.setAlignmentY(.5f);
        cuerpo.add(vacio);
        cuerpo.add(desplazamiento);
        add(cuerpo);
        add(pie(), BorderLayout.SOUTH);
        actualizarBoton();
    }

    private void configurarColumnas() {
        int[] anchos = {62, 190, 218, 153, 82, 133, 145};
        int[] minimos = {48, 112, 96, 67, 60, 123, 122};
        for (int columna = 0; columna < COLUMNAS.length; columna++) {
            var actual = tabla.getColumnModel().getColumn(columna);
            actual.setMinWidth(minimos[columna]);
            actual.setPreferredWidth(anchos[columna]);
            if (columna > 0 && columna < 5) actual.setCellRenderer(new CeldaCola());
        }
    }

    private JPanel pie() {
        JPanel pie = panel(new BorderLayout(), SUPERFICIE);
        pie.setBorder(BorderFactory.createCompoundBorder(linea(1, 0, 0, 0), margen(9, 20, 9, 20)));
        JLabel criterio = texto("Triaje → prioridad → llegada → ID", 11, SECUNDARIO);
        criterio.setIcon(Iconos.obtener("list-ordered", 14, AYUDA));
        pie.add(criterio, BorderLayout.WEST);
        JPanel leyenda = transparente(new FlowLayout(FlowLayout.RIGHT, 7, 0));
        for (int n = 1; n <= 5; n++) leyenda.add(IndicadorTriaje.nivel(n, true));
        pie.add(leyenda, BorderLayout.EAST);
        return pie;
    }

    public void alAtender(LongConsumer accion) {
        atender.addActionListener(evento -> {
            if (!episodios.isEmpty() && !abriendo) accion.accept(episodios.getFirst().id());
        });
    }

    public record Cambio(int nivel, int prioridad, String motivo) {}

    public void alReevaluar(Consumer<PacienteTriaje> accion) {
        reevaluar.addActionListener(e -> {
            int fila = tabla.getSelectedRow();
            if (fila >= 0 && fila < episodios.size()) accion.accept(episodios.get(fila));
        });
    }

    public Optional<Cambio> pedirReevaluacion(PacienteTriaje episodio) {
        var nivel = new JComboBox<>(new String[]{"T1", "T2", "T3", "T4", "T5"});
        nivel.setSelectedIndex(episodio.triaje() - 1);
        var prioridad = new JSpinner(new SpinnerNumberModel(episodio.prioridad(), 1, Integer.MAX_VALUE, 1));
        var motivo = new JTextArea(4, 26);
        motivo.setLineWrap(true);
        motivo.setWrapStyleWord(true);
        JPanel formulario = columna(null);
        formulario.add(destacado("Visita " + episodio.id() + " · " + episodio.paciente().getNombre() + " "
                + episodio.paciente().getApellidos(), 14, PETROLEO));
        formulario.add(Box.createVerticalStrut(8));
        var clasificacion = transparente(new FlowLayout(FlowLayout.LEFT, 9, 4));
        clasificacion.setAlignmentX(LEFT_ALIGNMENT);
        clasificacion.add(texto("Nivel", 13, TEXTO));
        clasificacion.add(nivel);
        clasificacion.add(texto("Prioridad", 13, TEXTO));
        clasificacion.add(prioridad);
        formulario.add(clasificacion);
        formulario.add(texto("Motivo de reevaluación", 13, TEXTO));
        var desplazamiento = new JScrollPane(motivo);
        desplazamiento.setAlignmentX(LEFT_ALIGNMENT);
        formulario.add(desplazamiento);
        while (JOptionPane.showConfirmDialog(this, formulario, "Reevaluar visita",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                prioridad.commitEdit();
                if (!motivo.getText().isBlank()) {
                    return Optional.of(new Cambio(nivel.getSelectedIndex() + 1, (Integer) prioridad.getValue(), motivo.getText()));
                }
                Dialogos.advertir(this, "Completa el motivo de la reevaluación.");
            } catch (java.text.ParseException ex) {
                Dialogos.advertir(this, "La prioridad debe ser un número entero positivo.");
            }
        }
        return Optional.empty();
    }

    public void mostrarReevaluando(boolean reevaluando) {
        this.reevaluando = reevaluando;
        actualizarBoton();
    }

    public void mostrarEspera(LocalDateTime ahora, List<Integer> intervalos) {
        this.ahora = ahora;
        this.intervalos = List.copyOf(intervalos);
        tabla.repaint();
    }

    private String espera(PacienteTriaje episodio) {
        if (ahora == null) return "—";
        long minutos = Math.max(0, Duration.between(episodio.llegada(), ahora).toMinutes());
        int intervalo = intervalos.get(episodio.triaje() - 1);
        boolean aviso = intervalo > 0 && Duration.between(episodio.evaluado(), ahora).toMinutes() >= intervalo;
        return minutos + " min" + (aviso ? " · Reevaluar" : "");
    }

    public void alIrAdmision(Runnable accion) { irAdmision.addActionListener(e -> accion.run()); }

    public void mostrarEpisodios(List<PacienteTriaje> episodios) {
        long seleccion = tabla.getSelectedRow() >= 0 && tabla.getSelectedRow() < this.episodios.size()
                ? this.episodios.get(tabla.getSelectedRow()).id() : -1;
        this.episodios = List.copyOf(episodios);
        ((AbstractTableModel) tabla.getModel()).fireTableDataChanged();
        alturaPrimeraFila();
        for (int i = 0; i < episodios.size() && seleccion >= 0; i++) {
            if (episodios.get(i).id() == seleccion) {
                tabla.setRowSelectionInterval(i, i);
                break;
            }
        }
        int tamaño = episodios.size();
        cantidad.setText(switch (tamaño) {
            case 0 -> "Sin pacientes";
            case 1 -> "1 paciente en espera";
            default -> tamaño + " pacientes en espera";
        });
        vacio.setVisible(tamaño == 0);
        tabla.setFocusable(tamaño > 0);
        actualizarBoton();
    }

    private void alturaPrimeraFila() {
        if (!episodios.isEmpty()) {
            tabla.setRowHeight(0, tabla.getWidth() < 840 ? 83 : tabla.getRowHeight());
        }
    }

    public void mostrarCambio(PacienteTriaje primero) {
        JButton entendido = boton("Entendido", null, false);
        entendido.addActionListener(e -> ocultarCambio());
        aviso.removeAll();
        aviso.setBorder(margen(10, 24, 10, 24));
        aviso.add(new AvisoEnLinea(AvisoEnLinea.Tipo.INFORMACION, "Cambió la primera posición de la cola. "
                + primero.paciente().getNombre() + " " + primero.paciente().getApellidos()
                + " figura primero con nivel T" + primero.triaje() + ".", entendido));
        aviso.setVisible(true);
        revalidate();
        repaint();
    }

    public void ocultarCambio() {
        aviso.setVisible(false);
    }

    public void mostrarApertura(boolean abriendo) {
        this.abriendo = abriendo;
        actualizarBoton();
    }

    private void actualizarBoton() {
        atender.setText(abriendo ? "Abriendo…" : "Atender al primero");
        icono(atender, abriendo ? "loader-circle" : "stethoscope", true);
        atender.setEnabled(!abriendo && !reevaluando && !episodios.isEmpty());
        reevaluar.setEnabled(!abriendo && !reevaluando && tabla.getSelectedRow() >= 0);
    }

    private final class ModeloCola extends AbstractTableModel {
        @Override public int getRowCount() { return episodios.size(); }
        @Override public int getColumnCount() { return COLUMNAS.length; }
        @Override public String getColumnName(int columna) { return COLUMNAS[columna]; }

        @Override
        public Object getValueAt(int fila, int columna) {
            var visita = episodios.get(fila);
            var paciente = visita.paciente();
            return switch (columna) {
                case 0 -> fila + 1;
                case 1 -> paciente.getNombre() + " " + paciente.getApellidos();
                case 2 -> visita.motivo().descripcion();
                case 3 -> "T" + visita.triaje() + " " + IndicadorTriaje.nombre(visita.triaje());
                case 4 -> "P" + visita.prioridad();
                case 5 -> FECHA.format(visita.llegada());
                case 6 -> espera(visita);
                default -> throw new IndexOutOfBoundsException(columna);
            };
        }
    }

    private final class CeldaCola implements TableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object valor, boolean seleccion, boolean foco,
                                                        int fila, int columna) {
            PacienteTriaje visita = episodios.get(fila);
            JPanel celda = panel(new BorderLayout(), seleccion ? SELECCION : SUPERFICIE);
            celda.setBorder(bordeCelda(seleccion, columna));
            if (columna == 1) {
                int anchoPaciente = t.getColumnModel().getColumn(columna).getWidth();
                celda.add(identidad(visita, valor.toString(), fila == 0, anchoPaciente));
            } else if (columna == 2) {
                var motivo = textoLargo(valor.toString(), 13, TEXTO);
                JPanel alineada = transparente(new GridBagLayout());
                var c = new GridBagConstraints();
                c.weightx = 1;
                c.fill = GridBagConstraints.HORIZONTAL;
                int ancho = Math.max(80, t.getColumnModel().getColumn(columna).getWidth() - 22);
                motivo.setSize(ancho, Short.MAX_VALUE);
                alineada.add(motivo, c);
                celda.add(alineada);
            } else {
                JPanel alineada = transparente(new GridBagLayout());
                var c = new GridBagConstraints();
                c.weightx = 1;
                c.anchor = GridBagConstraints.WEST;
                alineada.add(columna == 3 ? IndicadorTriaje.nivel(visita.triaje(), t.getColumnModel().getColumn(columna).getWidth() < 137)
                        : IndicadorTriaje.prioridad(visita.prioridad()), c);
                celda.add(alineada);
            }
            celda.setToolTipText(valor.toString());
            return celda;
        }

        private JPanel identidad(PacienteTriaje visita, String nombre, boolean siguiente, int ancho) {
            JPanel contenedor = transparente(new GridBagLayout());
            JPanel identidad = columna(null);
            var etiqueta = textoLargo(nombre, 13, PETROLEO);
            etiqueta.setFont(destacado("", 13, PETROLEO).getFont());
            etiqueta.setSize(Math.max(85, ancho - 22), Short.MAX_VALUE);
            identidad.add(etiqueta);
            identidad.add(Box.createVerticalStrut(3));
            JPanel detalles = transparente(new FlowLayout(FlowLayout.LEFT, 0, 0));
            detalles.add(texto(visita.paciente().getDocumento().toString(), 11, AYUDA));
            JLabel distintivo = siguiente ? insignia("SIGUIENTE", Color.WHITE, PETROLEO, PETROLEO) : null;
            boolean espacio = ancho >= 178;
            if (siguiente && espacio) {
                detalles.add(Box.createHorizontalStrut(6));
                detalles.add(distintivo);
            }
            detalles.setAlignmentX(LEFT_ALIGNMENT);
            identidad.add(detalles);
            if (siguiente && !espacio) identidad.add(distintivo);
            var c = new GridBagConstraints();
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            contenedor.add(identidad, c);
            return contenedor;
        }
    }
}
