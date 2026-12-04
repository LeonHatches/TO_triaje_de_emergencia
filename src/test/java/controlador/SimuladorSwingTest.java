package controlador;

import interfaz.Simulador;
import java.awt.Component;
import java.awt.Container;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import objetos.Motivo;
import org.junit.jupiter.api.Test;
import servicio.FifoExperimental;
import servicio.PrioridadClinica;
import servicio.ServicioSimulacion;
import servicio.ServicioSimulacion.Escenario;
import servicio.ServicioSimulacion.ModoComparacion;
import static org.junit.jupiter.api.Assertions.*;

class SimuladorSwingTest {
    @Test
    void adaptaLosControlesYConstruyeSoloLosParametrosDelModoActivo() throws Exception {
        enEdt(() -> {
            var vista = new Simulador();
            var modo = campo(vista, JComboBox.class, "Modo de comparación");
            var estrategia = campo(vista, JComboBox.class, "Estrategia común");
            var a = campo(vista, JSpinner.class, "Puestos A");
            var b = campo(vista, JSpinner.class, "Puestos B");
            var comunes = campo(vista, JSpinner.class, "Puestos por escenario");

            var inicial = vista.configuracion();
            assertEquals(ModoComparacion.CAPACIDAD, inicial.modo());
            assertInstanceOf(PrioridadClinica.class, inicial.estrategia());
            assertEquals(2, inicial.puestosA());
            assertEquals(4, inicial.puestosB());
            assertTrue(a.isEnabled());
            assertTrue(b.isEnabled());
            assertFalse(comunes.isEnabled());

            estrategia.setSelectedIndex(1);
            assertInstanceOf(FifoExperimental.class, vista.configuracion().estrategia());
            modo.setSelectedItem(ModoComparacion.ESTRATEGIAS);
            comunes.setValue(3);
            ((JSpinner.DefaultEditor) a.getEditor()).getTextField().setText("inválido");
            ((JSpinner.DefaultEditor) b.getEditor()).getTextField().setText("inválido");
            var experimental = vista.configuracion();
            assertEquals(3, experimental.puestosA());
            assertEquals(3, experimental.puestosB());
            assertNull(experimental.estrategia());
            assertFalse(estrategia.isEnabled());
            assertFalse(a.isEnabled());
            assertFalse(b.isEnabled());
            assertTrue(comunes.isEnabled());

            vista.mostrarOcupado(true);
            assertFalse(modo.isEnabled());
            assertFalse(comunes.isEnabled());
            vista.mostrarOcupado(false);
            assertTrue(modo.isEnabled());
            assertTrue(comunes.isEnabled());
            assertFalse(a.isEnabled());
            assertFalse(estrategia.isEnabled());

            modo.setSelectedItem(ModoComparacion.CAPACIDAD);
            ((JSpinner.DefaultEditor) a.getEditor()).getTextField().setValue(2);
            ((JSpinner.DefaultEditor) b.getEditor()).getTextField().setValue(4);
            assertInstanceOf(FifoExperimental.class, vista.configuracion().estrategia());
            assertTrue(estrategia.isEnabled());
            assertFalse(comunes.isEnabled());
            return null;
        });
    }

    @Test
    void ejecutaAmbosModosConSwingWorkerYPresentaSusEtiquetasEnEdt() throws Exception {
        var enEdt = new AtomicBoolean(true);
        var vista = enEdt(() -> {
            var panel = new Simulador();
            var tabla = componentes(panel).filter(JTable.class::isInstance).map(JTable.class::cast).findFirst().orElseThrow();
            tabla.getModel().addTableModelListener(e -> {
                if (!SwingUtilities.isEventDispatchThread()) enEdt.set(false);
            });
            new SimuladorController(new ServicioSimulacion(List.of(
                    new Motivo(201, "Urgente", 2, 1), new Motivo(401, "Menor urgencia", 4, 1))), panel);
            campo(panel, JSpinner.class, "Pacientes ficticios").setValue(5);
            campo(panel, JComboBox.class, "Demanda").setSelectedItem(Escenario.MASIVA);
            campo(panel, JSpinner.class, "Duración mínima (min)").setValue(4);
            campo(panel, JSpinner.class, "Duración máxima (min)").setValue(4);
            campo(panel, JSpinner.class, "Horizonte (min)").setValue(30);
            campo(panel, JSpinner.class, "Semilla").setValue(0L);
            return panel;
        });

        for (var modo : ModoComparacion.values()) {
            enEdt(() -> {
                campo(vista, JComboBox.class, "Modo de comparación").setSelectedItem(modo);
                boton(vista).doClick(0);
                assertFalse(boton(vista).isEnabled());
                return null;
            });
            esperar(() -> enEdt(() -> boton(vista).isEnabled()));
            enEdt(() -> {
                var tabla = componentes(vista).filter(JTable.class::isInstance).map(JTable.class::cast).findFirst().orElseThrow();
                assertEquals(13, tabla.getRowCount());
                vista.setSize(1100, 850);
                distribuir(vista);
                assertTrue(tabla.getHeight() >= tabla.getRowCount() * tabla.getRowHeight(),
                        "El panel debe conservar visibles las métricas de los cinco niveles");
                assertEquals("Estrategia", tabla.getValueAt(0, 0));
                assertEquals(new PrioridadClinica().nombre(), tabla.getValueAt(0, 1));
                assertEquals(modo == ModoComparacion.CAPACIDAD ? new PrioridadClinica().nombre()
                        : new FifoExperimental().nombre(), tabla.getValueAt(0, 2));
                assertEquals(2, tabla.getValueAt(1, 1));
                assertEquals(modo == ModoComparacion.CAPACIDAD ? 4 : 2, tabla.getValueAt(1, 2));
                assertTrue(componentes(vista).filter(JLabel.class::isInstance).map(JLabel.class::cast)
                        .anyMatch(etiqueta -> modo.toString().equals(etiqueta.getText())));
                assertTrue(componentes(vista).filter(JLabel.class::isInstance).map(JLabel.class::cast)
                        .anyMatch(etiqueta -> etiqueta.getText().startsWith("B (azul):")
                                && etiqueta.getText().contains(tabla.getValueAt(0, 2).toString())));
                return null;
            });
        }
        assertTrue(enEdt.get());
    }

    private static JButton boton(Simulador vista) {
        return componentes(vista).filter(JButton.class::isInstance).map(JButton.class::cast)
                .filter(b -> b.getText().startsWith("Simul")).findFirst().orElseThrow();
    }

    private static <T extends JComponent> T campo(Container vista, Class<T> tipo, String nombre) {
        return componentes(vista).filter(tipo::isInstance).map(tipo::cast)
                .filter(c -> nombre.equals(c.getAccessibleContext().getAccessibleName())).findFirst().orElseThrow();
    }

    private static Stream<Component> componentes(Component componente) {
        return componente instanceof Container padre
                ? Stream.concat(Stream.of(componente), Arrays.stream(padre.getComponents()).flatMap(SimuladorSwingTest::componentes))
                : Stream.of(componente);
    }

    private static void distribuir(Container padre) {
        padre.doLayout();
        for (var hijo : padre.getComponents()) {
            if (hijo instanceof Container contenedor) distribuir(contenedor);
        }
    }

    private static <T> T enEdt(Callable<T> tarea) throws Exception {
        var resultado = new FutureTask<>(tarea);
        SwingUtilities.invokeAndWait(resultado);
        return resultado.get();
    }

    private static void esperar(Callable<Boolean> condicion) throws Exception {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!condicion.call()) {
            assertTrue(System.nanoTime() < limite, "La simulación no terminó en cinco segundos.");
            Thread.sleep(25);
        }
    }
}
