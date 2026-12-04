package controlador;

import interfaz.AtencionPaciente;
import interfaz.BuscarPacientes;
import java.awt.Component;
import java.awt.Container;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import objetos.DatosClinicos;
import objetos.Diagnostico;
import objetos.Motivo;
import objetos.Paciente;
import objetos.PacienteTriaje;
import objetos.Registro;
import objetos.SituacionPaciente;
import org.junit.jupiter.api.Test;
import servicio.ServicioPacientes.Ficha;
import static objetos.Paciente.Documento.dni;
import static org.junit.jupiter.api.Assertions.*;

class DiagnosticosSwingTest {
    private static final LocalDateTime INICIO = LocalDateTime.of(2026, 12, 4, 10, 0);

    private PacienteTriaje episodio() {
        var paciente = new Paciente("Paciente", "Ficticio", LocalDate.of(1990, 1, 1), "Laboratorio", dni("00000001"));
        return new PacienteTriaje(1, paciente, new Motivo(301, "Motivo de ingreso", 3, 1), 3, 1,
                INICIO, PacienteTriaje.Estado.EN_ATENCION);
    }

    @Test
    void conservaRecetaYAccionesAccesiblesEnVentanasEstrechas() throws Exception {
        enEdt(() -> {
            for (var tamaño : List.of(new java.awt.Dimension(740, 580), new java.awt.Dimension(1060, 700))) {
                var vista = new AtencionPaciente(episodio(), 1, INICIO.toLocalDate());
                vista.setSize(tamaño);
                for (int i = 0; i < 3; i++) distribuir(vista);
                var receta = campo(vista, JTextArea.class, "Receta de la atención");
                assertTrue(receta.getHeight() >= 80, "La receta debe conservar espacio de edición, con desplazamiento si hace falta");
                var guardar = boton(vista, "Guardar atención");
                var posicion = SwingUtilities.convertPoint(guardar, 0, 0, vista);
                assertTrue(posicion.x >= 0 && posicion.y >= 0);
                assertTrue(posicion.x + guardar.getWidth() <= vista.getWidth());
                assertTrue(posicion.y + guardar.getHeight() <= vista.getHeight());
                assertTrue(guardar.getHeight() >= 25);
            }
            return null;
        });
    }

    @Test
    void agregaEditaEliminaYEnviaLosDiagnosticosEnSuOrden() throws Exception {
        enEdt(() -> {
            var vista = new AtencionPaciente(episodio(), 1, INICIO.toLocalDate());
            var editor = campo(vista, JTextField.class, "Descripción del diagnóstico");
            var lista = campo(vista, JList.class, "Diagnósticos de la atención");
            var receta = campo(vista, JTextArea.class, "Receta de la atención");
            var recibidos = new AtomicReference<List<Diagnostico>>();
            var recetaRecibida = new AtomicReference<String>();
            vista.alGuardar((diagnosticos, texto) -> {
                recibidos.set(diagnosticos);
                recetaRecibida.set(texto);
            });

            for (String descripcion : List.of("Diagnóstico primero", "Diagnóstico segundo", "Diagnóstico tercero")) {
                editor.setText(descripcion);
                boton(vista, "Agregar").doClick(0);
            }
            assertEquals(3, lista.getModel().getSize());
            lista.setSelectedIndex(1);
            assertEquals("Diagnóstico segundo", editor.getText());
            editor.setText("Diagnóstico segundo editado");
            boton(vista, "Guardar cambio").doClick(0);
            lista.setSelectedIndex(0);
            boton(vista, "Eliminar").doClick(0);
            receta.setText("Indicaciones generales de la atención");
            boton(vista, "Guardar atención").doClick(0);

            assertEquals(List.of(new Diagnostico("Diagnóstico segundo editado"), new Diagnostico("Diagnóstico tercero")),
                    recibidos.get());
            assertEquals(receta.getText(), recetaRecibida.get());
            assertThrows(UnsupportedOperationException.class, () -> recibidos.get().clear());
            return null;
        });
    }

    @Test
    void conservaBorradoresYDatosAnteValidacionOErrorDeGuardado() throws Exception {
        enEdt(() -> {
            var vista = new AtencionPaciente(episodio(), 1, INICIO.toLocalDate());
            var editor = campo(vista, JTextField.class, "Descripción del diagnóstico");
            var lista = campo(vista, JList.class, "Diagnósticos de la atención");
            var receta = campo(vista, JTextArea.class, "Receta de la atención");
            var llamadas = new AtomicInteger();
            vista.alGuardar((diagnosticos, texto) -> llamadas.incrementAndGet());

            editor.setText("Diagnóstico pendiente");
            receta.setText("Receta conservada");
            boton(vista, "Guardar atención").doClick(0);
            assertEquals(0, llamadas.get());
            assertEquals("Diagnóstico pendiente", editor.getText());
            boton(vista, "Agregar").doClick(0);
            editor.setText("  DIAGNÓSTICO   PENDIENTE  ");
            boton(vista, "Agregar").doClick(0);
            assertEquals(1, lista.getModel().getSize());
            assertEquals("  DIAGNÓSTICO   PENDIENTE  ", editor.getText());

            lista.setSelectedIndex(0);
            editor.setText("");
            boton(vista, "Guardar atención").doClick(0);
            assertEquals(0, llamadas.get(), "No debe descartarse una edición vacía sin avisar");
            boton(vista, "Guardar cambio").doClick(0);
            assertEquals(1, lista.getModel().getSize());
            assertEquals("", editor.getText());
            editor.setText("Diagnóstico pendiente");
            boton(vista, "Guardar atención").doClick(0);
            assertEquals(1, llamadas.get());

            vista.mostrarGuardando(true);
            assertFalse(boton(vista, "Agregar").isEnabled());
            assertFalse(boton(vista, "Eliminar").isEnabled());
            vista.mostrarGuardando(false);
            assertEquals(1, lista.getModel().getSize());
            assertEquals("Diagnóstico pendiente", editor.getText());
            assertEquals("Receta conservada", receta.getText());
            assertTrue(boton(vista, "Guardar atención").isEnabled());
            return null;
        });
    }

    @Test
    void elHistorialConservaUnaFilaYUnDetalleConTodosLosDiagnosticos() throws Exception {
        enEdt(() -> {
            var episodio = episodio();
            var diagnosticos = List.of(new Diagnostico("Diagnóstico uno"), new Diagnostico("Diagnóstico dos"),
                    new Diagnostico("Diagnóstico tres con acentos: infección y reacción. "
                            + "Descripción clínica ficticia suficientemente extensa para ocupar varias líneas en el detalle. ".repeat(4)));
            var registro = new Registro(episodio, INICIO, INICIO.plusMinutes(10), diagnosticos, "Receta única");
            var vista = new BuscarPacientes();
            vista.mostrarFicha(new Ficha(episodio.paciente(), DatosClinicos.VACIOS, List.of(registro), List.of()),
                    new SituacionPaciente(0, false), INICIO.toLocalDate());
            var tabla = campo(vista, JTable.class, "Historial de atenciones");
            assertEquals(1, tabla.getRowCount());
            assertEquals("DIAGNÓSTICOS", tabla.getColumnName(2));
            for (Diagnostico diagnostico : diagnosticos) {
                assertTrue(tabla.getValueAt(0, 2).toString().contains(diagnostico.descripcion()));
                assertTrue(componentes(vista).filter(JTextArea.class::isInstance).map(JTextArea.class::cast)
                        .anyMatch(texto -> texto.getText().contains(diagnostico.descripcion())));
            }
            var constancia = new AtomicReference<Registro>();
            vista.alConstancia(constancia::set);
            boton(vista, "Constancia PDF").doClick(0);
            assertSame(registro, constancia.get());
            assertEquals(3, constancia.get().diagnosticos().size());
            vista.setSize(1060, 700);
            vista.addNotify();
            try {
                for (int i = 0; i < 3; i++) {
                    distribuir(vista);
                    vista.validate();
                }
                var largo = componentes(vista).filter(JTextArea.class::isInstance).map(JTextArea.class::cast)
                        .filter(texto -> diagnosticos.getLast().descripcion().equals(texto.getToolTipText()))
                        .findFirst().orElseThrow();
                var ultimoCaracter = largo.modelToView2D(largo.getDocument().getLength() - 1);
                assertNotNull(ultimoCaracter);
                assertTrue(ultimoCaracter.getMaxY() <= largo.getHeight(), "El último carácter debe caber en el diagnóstico, sin recorte");
            } finally {
                vista.removeNotify();
            }
            return null;
        });
    }

    private static JButton boton(Container padre, String texto) {
        return componentes(padre).filter(JButton.class::isInstance).map(JButton.class::cast)
                .filter(b -> texto.equals(b.getText())).findFirst().orElseThrow();
    }

    private static <T extends JComponent> T campo(Container padre, Class<T> tipo, String nombre) {
        return componentes(padre).filter(tipo::isInstance).map(tipo::cast)
                .filter(c -> nombre.equals(c.getAccessibleContext().getAccessibleName())).findFirst().orElseThrow();
    }

    private static Stream<Component> componentes(Component componente) {
        return componente instanceof Container padre
                ? Stream.concat(Stream.of(componente), Arrays.stream(padre.getComponents()).flatMap(DiagnosticosSwingTest::componentes))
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
}
