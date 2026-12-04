package interfaz;

import java.awt.*;
import java.text.ParseException;
import java.util.Locale;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import servicio.ServicioAtencion;
import servicio.ServicioSimulacion;
import servicio.EstrategiaOrdenAtencion;
import servicio.FifoExperimental;
import servicio.PrioridadClinica;
import servicio.ServicioSimulacion.Escenario;
import servicio.ServicioSimulacion.ModoComparacion;
import servicio.ServicioSimulacion.Resultado;
import static interfaz.TemaVisual.*;

public final class Simulador extends JPanel {
    private final JComboBox<ModoComparacion> modo = new JComboBox<>(ModoComparacion.values());
    private final JComboBox<EstrategiaOrdenAtencion> estrategia = new JComboBox<>(
            new EstrategiaOrdenAtencion[]{new PrioridadClinica(), new FifoExperimental()});
    private final JComboBox<Escenario> demanda = new JComboBox<>(Escenario.values());
    private final JSpinner pacientes = entero(60, 1, 5000);
    private final JSpinner puestosA = entero(2, 1, ServicioAtencion.MAX_PUESTOS);
    private final JSpinner puestosB = entero(4, 1, ServicioAtencion.MAX_PUESTOS);
    private final JSpinner puestosComunes = entero(2, 1, ServicioAtencion.MAX_PUESTOS);
    private final JSpinner intervalo = entero(2, 1, 1440);
    private final JSpinner duracionMinima = entero(4, 1, 1440);
    private final JSpinner duracionMaxima = entero(12, 1, 1440);
    private final JSpinner horizonte = entero(120, 1, 10080);
    private final JSpinner semilla = new JSpinner(new SpinnerNumberModel(2026L, null, null, 1L));
    private final JButton simular = boton("Simular y comparar", "arrow-right", true);
    private final DefaultTableModel datos = new DefaultTableModel(new String[]{"MÉTRICA", "A", "B"}, 0) {
        @Override public boolean isCellEditable(int fila, int columna) { return false; }
    };
    private final JTable tabla = new JTable(datos);
    private final JPanel resultados = transparente(new BorderLayout(0, 9));
    private final GraficoCola grafico = new GraficoCola();
    private final JPanel seleccionEstrategia = transparente(new CardLayout());
    private final JPanel seleccionPuestos = transparente(new CardLayout());
    private final JPanel seleccionPuestosB = transparente(new CardLayout());
    private final JLabel descripcionModo = texto("", 12, SECUNDARIO);
    private final JLabel tituloComparacion = destacado("", 14, PETROLEO);
    private final JLabel leyendaA = texto("", 12, SECUNDARIO);
    private final JLabel leyendaB = texto("", 12, SECUNDARIO);
    private boolean ocupado;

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
        var configuracion = transparente(new BorderLayout(0, 8));
        configuracion.add(formulario());
        configuracion.add(descripcionModo, BorderLayout.SOUTH);
        cuerpo.add(configuracion, c);
        c.gridy = 1;
        c.insets.top = 15;
        cuerpo.add(resultados, c);
        c.gridy = 2;
        c.weighty = 1;
        cuerpo.add(Box.createGlue(), c);
        add(scroll(cuerpo));

        prepararTabla(tabla, 27);
        tabla.getTableHeader().setMinimumSize(tabla.getTableHeader().getPreferredSize());
        tabla.getColumnModel().getColumn(0).setPreferredWidth(180);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(190);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(190);
        tabla.getAccessibleContext().setAccessibleName("Comparación de resultados");
        var panelTabla = panel(new BorderLayout(), SUPERFICIE);
        panelTabla.add(tabla.getTableHeader(), BorderLayout.NORTH);
        panelTabla.add(tabla);
        var graficoPanel = panel(new BorderLayout(0, 8), SUPERFICIE);
        graficoPanel.setBorder(margen(11, 11, 10, 11));
        var tituloGrafico = columna(null);
        tituloGrafico.add(destacado("Evolución de la cola", 14, PETROLEO));
        tituloGrafico.add(leyendaA);
        tituloGrafico.add(leyendaB);
        graficoPanel.add(tituloGrafico, BorderLayout.NORTH);
        graficoPanel.add(grafico);

        var comparación = transparente(new GridLayout(1, 2, 13, 0));
        comparación.add(panelTabla);
        comparación.add(graficoPanel);
        resultados.add(tituloComparacion, BorderLayout.NORTH);
        resultados.add(comparación);
        resultados.add(texto("Las esperas se calculan para quienes iniciaron atención dentro del horizonte.", 12, SECUNDARIO),
                BorderLayout.SOUTH);
        resultados.setVisible(false);
        modo.addActionListener(e -> actualizarModo());
        actualizarModo();
    }

    private JPanel formulario() {
        JPanel campos = superficie(new GridLayout(0, 3, 12, 9));
        campos.setBorder(margen(14, 15, 14, 15));
        campos.add(campo("Modo de comparación", modo));
        seleccionEstrategia.add(campo("Estrategia común", estrategia), ModoComparacion.CAPACIDAD.name());
        seleccionEstrategia.add(campo("Estrategias A / B", texto("Clínica con Aging / FIFO", 12, TEXTO)),
                ModoComparacion.ESTRATEGIAS.name());
        campos.add(seleccionEstrategia);
        campos.add(campo("Demanda", demanda));
        campos.add(campo("Pacientes ficticios", pacientes));
        intervalo.setToolTipText("En llegada masiva, el intervalo separa grupos de hasta cinco pacientes.");
        campos.add(campo("Intervalo de llegada (min)", intervalo));
        campos.add(campo("Horizonte (min)", horizonte));
        seleccionPuestos.add(campo("Puestos A", puestosA), ModoComparacion.CAPACIDAD.name());
        seleccionPuestos.add(campo("Puestos por escenario", puestosComunes), ModoComparacion.ESTRATEGIAS.name());
        campos.add(seleccionPuestos);
        seleccionPuestosB.add(campo("Puestos B", puestosB), ModoComparacion.CAPACIDAD.name());
        seleccionPuestosB.add(campo("Capacidad A / B", texto("Misma cantidad de puestos", 12, TEXTO)),
                ModoComparacion.ESTRATEGIAS.name());
        campos.add(seleccionPuestosB);
        campos.add(campo("Semilla", semilla));
        campos.add(campo("Duración mínima (min)", duracionMinima));
        campos.add(campo("Duración máxima (min)", duracionMaxima));
        return campos;
    }

    private void actualizarModo() {
        ModoComparacion seleccionado = (ModoComparacion) modo.getSelectedItem();
        for (var panel : new JPanel[]{seleccionEstrategia, seleccionPuestos, seleccionPuestosB}) {
            ((CardLayout) panel.getLayout()).show(panel, seleccionado.name());
        }
        boolean capacidad = seleccionado == ModoComparacion.CAPACIDAD;
        estrategia.setEnabled(!ocupado && capacidad);
        puestosA.setEnabled(!ocupado && capacidad);
        puestosB.setEnabled(!ocupado && capacidad);
        puestosComunes.setEnabled(!ocupado && !capacidad);
        descripcionModo.setText(capacidad
                ? "Misma carga y estrategia en A y B; se comparan las cantidades de puestos."
                : "Misma carga y puestos. FIFO es una alternativa experimental exclusiva del simulador.");
        revalidate();
        repaint();
    }

    private JPanel campo(String nombre, JComponent entrada) {
        JPanel fila = transparente(new BorderLayout(0, 5));
        var etiqueta = texto(nombre, 12, SECUNDARIO);
        etiqueta.setLabelFor(entrada);
        entrada.getAccessibleContext().setAccessibleName(nombre);
        fila.add(etiqueta, BorderLayout.NORTH);
        fila.add(entrada);
        return fila;
    }

    private static JSpinner entero(int valor, int minimo, int maximo) {
        return new JSpinner(new SpinnerNumberModel(valor, minimo, maximo, 1));
    }

    public ServicioSimulacion.Configuracion configuracion() throws ParseException {
        for (var campo : new JSpinner[]{pacientes, intervalo, duracionMinima,
                duracionMaxima, horizonte, semilla}) {
            campo.commitEdit();
        }
        var seleccion = (ModoComparacion) modo.getSelectedItem();
        var builder = ServicioSimulacion.Configuracion.builder()
                .pacientes((Integer) pacientes.getValue())
                .intervalo((Integer) intervalo.getValue())
                .duracionMinima((Integer) duracionMinima.getValue())
                .duracionMaxima((Integer) duracionMaxima.getValue())
                .horizonte((Integer) horizonte.getValue())
                .semilla(((Number) semilla.getValue()).longValue())
                .escenario((Escenario) demanda.getSelectedItem())
                .modo(seleccion);
        if (seleccion == ModoComparacion.CAPACIDAD) {
            puestosA.commitEdit();
            puestosB.commitEdit();
            builder.puestosA((Integer) puestosA.getValue()).puestosB((Integer) puestosB.getValue())
                    .estrategia((EstrategiaOrdenAtencion) estrategia.getSelectedItem());
        } else {
            puestosComunes.commitEdit();
            builder.puestosComunes((Integer) puestosComunes.getValue());
        }
        return builder.build();
    }

    public void alSimular(Runnable accion) { simular.addActionListener(e -> accion.run()); }

    public void mostrarOcupado(boolean ocupado) {
        this.ocupado = ocupado;
        simular.setEnabled(!ocupado);
        simular.setText(ocupado ? "Simulando…" : "Simular y comparar");
        for (var campo : new JComponent[]{modo, demanda, pacientes, intervalo, duracionMinima,
                duracionMaxima, horizonte, semilla}) {
            campo.setEnabled(!ocupado);
        }
        actualizarModo();
    }

    public void mostrar(ServicioSimulacion.Comparacion comparacion) {
        Resultado a = comparacion.a(), b = comparacion.b();
        tituloComparacion.setText(comparacion.modo().toString());
        leyendaA.setText("A (verde): " + a.estrategia() + " · " + a.puestos() + " puestos");
        leyendaB.setText("B (azul): " + b.estrategia() + " · " + b.puestos() + " puestos");
        for (var leyenda : new JLabel[]{leyendaA, leyendaB}) {
            leyenda.setMaximumSize(new Dimension(Integer.MAX_VALUE, leyenda.getPreferredSize().height));
        }
        datos.setRowCount(0);
        fila("Estrategia", a.estrategia(), b.estrategia());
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
        tabla.setMinimumSize(new Dimension(0, tabla.getPreferredSize().height));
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
