package interfaz;

import java.awt.*;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.swing.*;
import servicio.ServicioTriaje;
import static interfaz.TemaVisual.*;

public final class Monitoreo extends JPanel {
    private final JButton configurar = boton("Intervalos de reevaluación", null, false);
    private final JLabel[] valores = new JLabel[4];
    private final JLabel puestos = texto("Puestos disponibles: —", 13, SECUNDARIO);
    private final JProgressBar[] niveles = new JProgressBar[5];
    private final JLabel[] cantidadNivel = new JLabel[5];

    public Monitoreo() {
        super(new BorderLayout());
        setBackground(LIENZO);
        JPanel cabecera = cabecera("Monitoreo");
        cabecera.add(configurar, BorderLayout.EAST);
        add(cabecera, BorderLayout.NORTH);

        JPanel cuerpo = new PanelDesplazable(new BorderLayout(0, 18), LIENZO);
        cuerpo.setBorder(margen(22, 24, 22, 24));
        JPanel totales = superficie(new GridLayout(1, 4, 10, 0));
        totales.setBorder(margen(15, 16, 15, 16));
        String[] nombres = {"En espera", "En atención", "Atendidos hoy", "Espera media actual"};
        for (int i = 0; i < valores.length; i++) {
            JPanel dato = columna(null);
            dato.add(texto(nombres[i], 12, SECUNDARIO));
            valores[i] = titulo("—", 23, PETROLEO);
            dato.add(valores[i]);
            totales.add(dato);
        }
        cuerpo.add(totales, BorderLayout.NORTH);

        JPanel distribucion = superficie(new BorderLayout(0, 13));
        distribucion.setBorder(margen(16, 16, 16, 16));
        distribucion.add(destacado("Pacientes en espera por nivel", 14, PETROLEO), BorderLayout.NORTH);
        JPanel barras = transparente(new GridLayout(0, 1, 0, 9));
        for (int i = 0; i < niveles.length; i++) {
            JPanel fila = transparente(new BorderLayout(10, 0));
            fila.add(IndicadorTriaje.nivel(i + 1, true), BorderLayout.WEST);
            JProgressBar barra = new JProgressBar();
            barra.setForeground(IndicadorTriaje.color(i + 1));
            barra.setBackground(BORDE);
            barra.setPreferredSize(new Dimension(0, 14));
            barra.getAccessibleContext().setAccessibleName("Pacientes en espera T" + (i + 1));
            niveles[i] = barra;
            fila.add(barra);
            var cantidad = destacado("0", 12, TEXTO);
            cantidad.setPreferredSize(new Dimension(37, 0));
            cantidad.setHorizontalAlignment(SwingConstants.RIGHT);
            cantidadNivel[i] = cantidad;
            fila.add(cantidad, BorderLayout.EAST);
            barras.add(fila);
        }
        distribucion.add(barras);
        var ancla = transparente(new BorderLayout());
        ancla.add(distribucion, BorderLayout.NORTH);
        cuerpo.add(ancla);
        puestos.setBorder(margen(0, 3, 0, 0));
        cuerpo.add(puestos, BorderLayout.SOUTH);
        add(scroll(cuerpo));
    }

    public void alConfigurar(Runnable accion) {
        configurar.addActionListener(e -> accion.run());
    }

    public void mostrar(ServicioTriaje.Monitoreo resumen) {
        valores[0].setText(Integer.toString(resumen.enEspera()));
        valores[1].setText(Integer.toString(resumen.enAtencion()));
        valores[2].setText(Integer.toString(resumen.atendidosHoy()));
        valores[3].setText(resumen.enEspera() == 0 ? "—"
                : String.format(Locale.getDefault(), "%.1f min", resumen.promedioEsperaMinutos()));
        puestos.setText("Puestos disponibles: " + resumen.puestosDisponibles() + " de " + resumen.puestosTotales());
        for (int i = 0; i < niveles.length; i++) {
            int cantidad = resumen.distribucion().get(i);
            niveles[i].setMaximum(Math.max(1, resumen.enEspera()));
            niveles[i].setValue(cantidad);
            cantidadNivel[i].setText(Integer.toString(cantidad));
        }
    }

    public Optional<List<Integer>> pedirIntervalos(List<Integer> actuales) {
        JPanel formulario = columna(null);
        formulario.add(texto("Minutos desde la última evaluación. 0 desactiva el aviso.", 13, TEXTO));
        formulario.add(texto("Estos intervalos son parámetros académicos de demostración.", 12, SECUNDARIO));
        JPanel campos = transparente(new GridLayout(0, 2, 9, 7));
        campos.setBorder(margen(12, 0, 0, 0));
        campos.setAlignmentX(LEFT_ALIGNMENT);
        var controles = new ArrayList<JSpinner>();
        for (int i = 0; i < 5; i++) {
            campos.add(IndicadorTriaje.nivel(i + 1, false));
            var control = new JSpinner(new SpinnerNumberModel(actuales.get(i).intValue(), 0, 1440, 1));
            control.getAccessibleContext().setAccessibleName("Minutos para T" + (i + 1));
            controles.add(control);
            campos.add(control);
        }
        formulario.add(campos);
        while (JOptionPane.showConfirmDialog(this, formulario, "Intervalos de reevaluación",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                for (var control : controles) control.commitEdit();
                return Optional.of(controles.stream().map(control -> (Integer) control.getValue()).toList());
            } catch (ParseException ex) {
                Dialogos.advertir(this, "Usa un número entero entre 0 y 1440 minutos.");
            }
        }
        return Optional.empty();
    }
}
