package interfaz;

import java.awt.*;
import java.text.ParseException;
import java.util.Locale;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import servicio.ServicioAtencion;
import servicio.ServicioSimulacion;
import servicio.ServicioSimulacion.Escenario;
import servicio.ServicioSimulacion.Resultado;
import static interfaz.TemaVisual.*;

public final class Simulador extends JPanel {
    private final JComboBox<Escenario> demanda = new JComboBox<>(Escenario.values());
    private final JSpinner pacientes = entero(60, 1, 5000);
    private final JSpinner puestosA = entero(2, 1, ServicioAtencion.MAX_PUESTOS);
    private final JSpinner puestosB = entero(4, 1, ServicioAtencion.MAX_PUESTOS);
    private final JSpinner intervalo = entero(2, 1, 1440);
    private final JSpinner duracionMinima = entero(4, 1, 1440);
    private final JSpinner duracionMaxima = entero(12, 1, 1440);
    private final JSpinner horizonte = entero(120, 1, 10080);
    private final JSpinner semilla = new JSpinner(new SpinnerNumberModel(2026L, null, null, 1L));
    private final JButton simular = boton("Simular y comparar", "arrow-right", true);
    private final DefaultTableModel datos = new DefaultTableModel(new String[]{"MÉTRICA", "A", "B"}, 0) {
        @Override public boolean isCellEditable(int fila, int columna) { return false; }
    };
    private final JPanel resultados = transparente(new BorderLayout(0, 9));
    private final GraficoCola grafico = new GraficoCola();

    public Simulador() {
        super(new BorderLayout());
        setBackground(LIENZO);
        JPanel cabecera = cabecera("Simulador");
        cabecera.add(simular, BorderLayout.EAST);
        add(cabecera, BorderLayout.NORTH);

        JPanel cuerpo = new PanelDesplazable(new GridBagLayout(), LIENZO);
        cuerpo.setBorder(margen(18, 24, 20, 24));
        var c = new GridBagConstraints();
        c.gridx = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.NORTH;
        cuerpo.add(formulario(), c);
        c.gridy = 1;
        c.insets.top = 15;
        cuerpo.add(resultados, c);
        c.gridy = 2;
        c.weighty = 1;
        cuerpo.add(Box.createGlue(), c);
        add(scroll(cuerpo));

        var tabla = new JTable(datos);
        prepararTabla(tabla, 27);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(200);
        tabla.getAccessibleContext().setAccessibleName("Comparación de resultados");
        var panelTabla = panel(new BorderLayout(), SUPERFICIE);
        panelTabla.add(tabla.getTableHeader(), BorderLayout.NORTH);
        panelTabla.add(tabla);
        var graficoPanel = panel(new BorderLayout(0, 8), SUPERFICIE);
        graficoPanel.setBorder(margen(11, 11, 10, 11));
        var tituloGrafico = columna(null);
        tituloGrafico.add(destacado("Evolución de la cola", 14, PETROLEO));
        tituloGrafico.add(texto("A (verde) · B (azul)", 12, SECUNDARIO));
        graficoPanel.add(tituloGrafico, BorderLayout.NORTH);
        graficoPanel.add(grafico);

        var comparación = transparente(new GridLayout(1, 2, 13, 0));
        comparación.add(panelTabla);
        comparación.add(graficoPanel);
        resultados.add(comparación);
        resultados.add(texto("Las esperas se calculan para quienes iniciaron atención dentro del horizonte.", 12, SECUNDARIO),
                BorderLayout.SOUTH);
        resultados.setVisible(false);
    }

    private JPanel formulario() {
        JPanel campos = superficie(new GridLayout(3, 3, 12, 9));
        campos.setBorder(margen(14, 15, 14, 15));
        campos.add(campo("Demanda", demanda));
        campos.add(campo("Pacientes ficticios", pacientes));
        intervalo.setToolTipText("En llegada masiva, el intervalo separa grupos de hasta cinco pacientes.");
        campos.add(campo("Intervalo de llegada (min)", intervalo));
        campos.add(campo("Puestos A", puestosA));
        campos.add(campo("Puestos B", puestosB));
        campos.add(campo("Horizonte (min)", horizonte));
        campos.add(campo("Duración mínima (min)", duracionMinima));
        campos.add(campo("Duración máxima (min)", duracionMaxima));
        campos.add(campo("Semilla", semilla));
        return campos;
    }

    private JPanel campo(String nombre, JComponent entrada) {
        JPanel fila = transparente(new BorderLayout(0, 5));
        var etiqueta = texto(nombre, 12, SECUNDARIO);
        etiqueta.setLabelFor(entrada);
        fila.add(etiqueta, BorderLayout.NORTH);
        fila.add(entrada);
        return fila;
    }

    private static JSpinner entero(int valor, int minimo, int maximo) {
        return new JSpinner(new SpinnerNumberModel(valor, minimo, maximo, 1));
    }

    public ServicioSimulacion.Configuracion configuracion() throws ParseException {
        for (var campo : new JSpinner[]{pacientes, puestosA, puestosB, intervalo, duracionMinima,
                duracionMaxima, horizonte, semilla}) {
            campo.commitEdit();
        }
        return new ServicioSimulacion.Configuracion((Integer) pacientes.getValue(), (Integer) puestosA.getValue(),
                (Integer) puestosB.getValue(), (Integer) intervalo.getValue(), (Integer) duracionMinima.getValue(),
                (Integer) duracionMaxima.getValue(), (Integer) horizonte.getValue(), ((Number) semilla.getValue()).longValue(),
                (Escenario) demanda.getSelectedItem());
    }

    public void alSimular(Runnable accion) { simular.addActionListener(e -> accion.run()); }

    public void mostrarOcupado(boolean ocupado) {
        simular.setEnabled(!ocupado);
        simular.setText(ocupado ? "Simulando…" : "Simular y comparar");
        for (var campo : new JComponent[]{demanda, pacientes, puestosA, puestosB, intervalo, duracionMinima,
                duracionMaxima, horizonte, semilla}) {
            campo.setEnabled(!ocupado);
        }
    }

    public void mostrar(ServicioSimulacion.Comparacion comparacion) {
        Resultado a = comparacion.a(), b = comparacion.b();
        datos.setRowCount(0);
        fila("Puestos", a.puestos(), b.puestos());
        fila("Pacientes generados", a.generados(), b.generados());
        fila("Atendidos al cierre", a.atendidos(), b.atendidos());
        fila("En atención al cierre", a.enAtencion(), b.enAtencion());
        fila("En espera al cierre", a.pendientes(), b.pendientes());
        fila("Espera promedio (min)", minutos(a.esperaMedia()), minutos(b.esperaMedia()));
        fila("Espera máxima (min)", minutos(a.esperaMaxima()), minutos(b.esperaMaxima()));
        for (int i = 0; i < 5; i++) {
            fila("Espera media T" + (i + 1) + " (min)", mediaNivel(a.esperaPorNivel().get(i)), mediaNivel(b.esperaPorNivel().get(i)));
        }
        grafico.mostrar(a, b);
        resultados.setVisible(true);
        revalidate();
    }

    private void fila(String titulo, Object a, Object b) { datos.addRow(new Object[]{titulo, a, b}); }

    private String mediaNivel(ServicioSimulacion.MediaNivel nivel) {
        return nivel.iniciadas() == 0 ? "—" : minutos(nivel.minutos());
    }

    private String minutos(double cantidad) { return String.format(Locale.getDefault(), "%.1f", cantidad); }

    private static final class GraficoCola extends JPanel {
        private Resultado a, b;

        GraficoCola() {
            setBackground(SUPERFICIE);
            setPreferredSize(new Dimension(420, 152));
            getAccessibleContext().setAccessibleName("Evolución de pacientes pendientes por minuto virtual");
        }

        void mostrar(Resultado a, Resultado b) {
            this.a = a;
            this.b = b;
            repaint();
        }

        @Override protected void paintComponent(Graphics grafico) {
            super.paintComponent(grafico);
            if (a == null || b == null) return;
            Graphics2D g = (Graphics2D) grafico.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int izquierda = 44, base = getHeight() - 28;
                int ancho = Math.max(1, getWidth() - izquierda - 53);
                int alto = Math.max(1, base - 14);
                int tiempo = a.cola().getLast().minuto();
                int maximo = Math.max(1, java.util.stream.Stream.concat(a.cola().stream(), b.cola().stream())
                        .mapToInt(ServicioSimulacion.Punto::enCola).max().orElse(0));
                g.setColor(SECUNDARIO);
                g.drawLine(izquierda, base - alto, izquierda, base);
                g.drawLine(izquierda, base, izquierda + ancho, base);
                g.drawString(Integer.toString(maximo), 7, base - alto + 5);
                g.drawString("0", izquierda - 2, base + 17);
                g.drawString(tiempo + " min", izquierda + ancho - 20, base + 17);
                trazar(g, b, INFO, izquierda, base, ancho, alto, tiempo, maximo);
                trazar(g, a, MARCA, izquierda, base, ancho, alto, tiempo, maximo);
            } finally {
                g.dispose();
            }
        }

        private void trazar(Graphics2D g, Resultado resultado, Color color, int izquierda, int base,
                            int ancho, int alto, int tiempo, int maximo) {
            g.setColor(color);
            g.setStroke(new BasicStroke(2f));
            int x = izquierda, y = base;
            for (var punto : resultado.cola()) {
                int nuevoX = izquierda + ancho * punto.minuto() / tiempo;
                int nuevoY = base - alto * punto.enCola() / maximo;
                g.drawLine(x, y, nuevoX, y);
                g.drawLine(nuevoX, y, nuevoX, nuevoY);
                x = nuevoX;
                y = nuevoY;
            }
        }
    }
}
