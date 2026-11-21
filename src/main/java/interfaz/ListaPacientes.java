package interfaz;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.LongConsumer;
import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import objetos.PacienteTriaje;

public final class ListaPacientes extends JPanel implements Colores {
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String[] COLUMNAS = {"Orden", "Nombre", "Motivo", "Llegada"};
    private final AbstractTableModel modelo = new AbstractTableModel() {
        @Override
        public int getRowCount() {
            return episodios.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNAS.length;
        }

        @Override
        public String getColumnName(int columna) {
            return COLUMNAS[columna];
        }

        @Override
        public Object getValueAt(int fila, int columna) {
            var episodio = episodios.get(fila);
            var paciente = episodio.paciente();
            return switch (columna) {
                case 0 -> fila + 1;
                case 1 -> paciente.getNombre() + " " + paciente.getApellidos();
                case 2 -> episodio.motivo().descripcion();
                case 3 -> FECHA.format(episodio.llegada());
                default -> throw new IndexOutOfBoundsException(columna);
            };
        }
    };
    private final JButton atender = new JButton("Atender al primero");
    private List<PacienteTriaje> episodios = List.of();
    private boolean abriendo;

    public ListaPacientes() {
        super(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        setBackground(AZUL_MUY_CLARO);

        JLabel titulo = new JLabel("Listado de pacientes de acuerdo a la prioridad", SwingConstants.CENTER);
        titulo.setFont(new Font("Tahoma", Font.BOLD, 25));
        titulo.setForeground(AZUL_BRILLANTE);
        add(titulo, BorderLayout.NORTH);

        JTable tabla = new JTable(modelo);
        tabla.setRowHeight(40);
        tabla.getTableHeader().setBackground(AZUL_BRILLANTE);
        tabla.getTableHeader().setForeground(Color.WHITE);
        tabla.getTableHeader().setFont(new Font("Tahoma", Font.BOLD, 14));
        tabla.getTableHeader().setReorderingAllowed(false);
        tabla.setGridColor(AZUL_MEDIO);
        tabla.setShowGrid(true);
        tabla.setFont(new Font("Tahoma", Font.PLAIN, 13));
        tabla.setBackground(AZUL_CLARO);
        tabla.setSelectionBackground(AZUL_MEDIO);
        tabla.setSelectionForeground(Color.WHITE);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(55);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(150);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(245);
        tabla.getColumnModel().getColumn(3).setPreferredWidth(128);
        JScrollPane desplazamiento = new JScrollPane(tabla);
        desplazamiento.setPreferredSize(new Dimension(600, 300));
        add(desplazamiento, BorderLayout.CENTER);

        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        acciones.setOpaque(false);
        atender.setBackground(AZUL_BRILLANTE);
        atender.setForeground(Color.WHITE);
        atender.setFocusPainted(false);
        atender.setEnabled(false);
        acciones.add(atender);
        add(acciones, BorderLayout.SOUTH);
    }

    public void alAtender(LongConsumer accion) {
        atender.addActionListener(evento -> accion.accept(episodios.getFirst().id()));
    }

    public void mostrarEpisodios(List<PacienteTriaje> episodios) {
        this.episodios = List.copyOf(episodios);
        modelo.fireTableDataChanged();
        actualizarBoton();
    }

    public void mostrarApertura(boolean abriendo) {
        this.abriendo = abriendo;
        actualizarBoton();
    }

    private void actualizarBoton() {
        atender.setEnabled(!abriendo && !episodios.isEmpty());
    }
}
