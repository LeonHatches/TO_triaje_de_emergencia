package interfaz;

import java.awt.*;
import java.text.ParseException;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import objetos.PuestoAtencion;
import servicio.ServicioAtencion;
import static interfaz.TemaVisual.*;

public final class PuestosAtencion extends JPanel {
    private static final String[] COLUMNAS = {"PUESTO", "ESTADO", "PACIENTE", "VISITA", "INICIO"};
    private final JLabel total = texto("—", 12, AYUDA);
    private final JButton configurar = boton("Configurar puestos", null, false);
    private final JButton abrir = boton("Asignar al primero", "stethoscope", true);
    private final JTable tabla = new JTable(new Modelo());
    private List<PuestoAtencion> puestos = List.of();
    private boolean ocupado;

    public PuestosAtencion() {
        super(new BorderLayout());
        setBackground(SUPERFICIE);
        var acciones = transparente(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        acciones.add(configurar);
        acciones.add(abrir);
        var cabecera = cabecera("Atenciones", total);
        cabecera.add(acciones, BorderLayout.EAST);
        add(cabecera, BorderLayout.NORTH);
        prepararTabla(tabla, 48);
        tabla.getAccessibleContext().setAccessibleName("Puestos de atención médica");
        tabla.getColumnModel().getColumn(2).setPreferredWidth(245);
        tabla.getColumnModel().getColumn(4).setPreferredWidth(148);
        tabla.getSelectionModel().addListSelectionListener(e -> actualizarAcciones());
        add(scroll(tabla));
        actualizarAcciones();
    }

    public void alAbrir(Consumer<PuestoAtencion> accion) {
        abrir.addActionListener(e -> {
            PuestoAtencion puesto = seleccionado();
            if (puesto != null) accion.accept(puesto);
        });
    }

    public void alConfigurar(Runnable accion) {
        configurar.addActionListener(e -> accion.run());
    }

    public void mostrar(List<PuestoAtencion> datos) {
        PuestoAtencion anterior = seleccionado();
        puestos = List.copyOf(datos);
        ((AbstractTableModel) tabla.getModel()).fireTableDataChanged();
        if (anterior != null) {
            for (int i = 0; i < puestos.size(); i++) {
                if (puestos.get(i).numero() == anterior.numero()) {
                    tabla.setRowSelectionInterval(i, i);
                    break;
                }
            }
        }
        long disponibles = puestos.stream().filter(p -> !p.ocupado()).count();
        total.setText(disponibles + " de " + puestos.size() + " disponibles");
        actualizarAcciones();
    }

    public void mostrarOcupado(boolean ocupado) {
        this.ocupado = ocupado;
        actualizarAcciones();
    }

    public OptionalInt pedirCantidad(int actual) {
        var cantidad = new JSpinner(new SpinnerNumberModel(actual, 1, ServicioAtencion.MAX_PUESTOS, 1));
        var formulario = transparente(new BorderLayout(10, 0));
        formulario.add(texto("Cantidad de puestos", 13, TEXTO), BorderLayout.WEST);
        formulario.add(cantidad, BorderLayout.CENTER);
        while (JOptionPane.showConfirmDialog(this, formulario, "Configurar puestos",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                cantidad.commitEdit();
                return OptionalInt.of((Integer) cantidad.getValue());
            } catch (ParseException ex) {
                Dialogos.advertir(this, "Ingresa una cantidad válida.");
            }
        }
        return OptionalInt.empty();
    }

    private PuestoAtencion seleccionado() {
        int fila = tabla.getSelectedRow();
        return fila >= 0 && fila < puestos.size() ? puestos.get(fila) : null;
    }

    private void actualizarAcciones() {
        PuestoAtencion puesto = seleccionado();
        abrir.setText(puesto != null && puesto.ocupado() ? "Continuar atención" : "Asignar al primero");
        abrir.setEnabled(!ocupado && puesto != null);
        configurar.setEnabled(!ocupado && !puestos.isEmpty());
    }

    private final class Modelo extends AbstractTableModel {
        @Override public int getColumnCount() { return COLUMNAS.length; }
        @Override public int getRowCount() { return puestos.size(); }
        @Override public String getColumnName(int columna) { return COLUMNAS[columna]; }

        @Override
        public Object getValueAt(int fila, int columna) {
            var puesto = puestos.get(fila);
            var visita = puesto.episodio();
            return switch (columna) {
                case 0 -> puesto.numero();
                case 1 -> puesto.ocupado() ? "Ocupado" : "Disponible";
                case 2 -> puesto.ocupado() ? visita.paciente().getNombre() + " " + visita.paciente().getApellidos() : "—";
                case 3 -> puesto.ocupado() ? visita.id() : "—";
                case 4 -> puesto.ocupado() ? FECHA.format(puesto.inicio()) : "—";
                default -> throw new IndexOutOfBoundsException(columna);
            };
        }
    }
}
