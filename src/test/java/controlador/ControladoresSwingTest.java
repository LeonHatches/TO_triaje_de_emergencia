package controlador;

import interfaz.BuscarPacientes;
import interfaz.ListaPacientes;
import interfaz.PanelIngresarPaciente;
import java.awt.Component;
import java.awt.Container;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import objetos.Paciente.Documento;
import objetos.Paciente.TipoDocumento;
import objetos.PacienteTriaje;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import persistencia.AtencionesSQLite;
import persistencia.BaseSQLite;
import persistencia.PacientesSQLite;
import persistencia.TriajeSQLite;
import servicio.ColaAtencionTreap;
import servicio.EventosTriaje;
import servicio.PrioridadTriaje;
import servicio.ServicioAtencion;
import servicio.ServicioPacientes;
import servicio.ServicioTriaje;
import static objetos.Paciente.Documento.dni;
import static org.junit.jupiter.api.Assertions.*;

class ControladoresSwingTest {
    @TempDir
    Path temporal;

    @Test
    void actualizaColaEFichaEnEdtYEnviaElIdDelPrimerEpisodio() throws Exception {
        var base = new BaseSQLite(temporal.resolve("swing.sqlite"));
        var pacientes = new PacientesSQLite(base);
        var atenciones = new AtencionesSQLite(base);
        var reloj = Clock.fixed(Instant.parse("2026-11-26T18:30:00Z"), ZoneOffset.UTC);
        var eventos = new EventosTriaje();
        var triaje = new ServicioTriaje(pacientes, new TriajeSQLite(base), referencia -> new ColaAtencionTreap(PrioridadTriaje.porUrgencia(referencia)),
                eventos, reloj);
        var servicioPacientes = new ServicioPacientes(pacientes, atenciones, new TriajeSQLite(base));
        var servicioAtencion = new ServicioAtencion(atenciones, eventos, reloj);
        var motivos = triaje.motivos();
        var enEdt = new AtomicBoolean(true);
        var apertura = new LinkedBlockingQueue<PacienteTriaje>();
        var cambiosCola = new LinkedBlockingQueue<Integer>();

        var vistas = enEdt(() -> {
            var cola = new ListaPacientes(motivos);
            var tabla = buscar(cola, JTable.class);
            tabla.getModel().addTableModelListener(evento -> {
                if (!SwingUtilities.isEventDispatchThread()) {
                    enEdt.set(false);
                }
                cambiosCola.add(tabla.getRowCount());
            });
            var busqueda = new BuscarPacientes();
            new PacienteController(servicioPacientes, triaje, eventos, new PanelIngresarPaciente(motivos), busqueda);
            new TriajeController(triaje, eventos, cola, episodio -> {
                if (!SwingUtilities.isEventDispatchThread()) {
                    enEdt.set(false);
                }
                apertura.add(episodio);
            });
            return new Vistas(cola, busqueda, tabla);
        });

        triaje.registrar("Persona ficticia", "Simulación", "01/01/2000", "Calle inventada", dni("00000001"), 102);
        esperar(() -> enEdt(() -> vistas.tabla.getRowCount() == 1));
        assertEquals(1, cambiosCola.poll(5, TimeUnit.SECONDS));

        enEdt(() -> {
            JTextField dni = buscar(vistas.busqueda, JTextField.class);
            dni.setText("00000001");
            dni.postActionEvent();
            botonAtender(vistas.cola).doClick(0);
            return null;
        });
        var episodio = apertura.poll(5, TimeUnit.SECONDS);
        assertNotNull(episodio);
        assertEquals("00000001", episodio.paciente().getDocumento().numero());
        esperar(() -> enEdt(() -> componentes(vistas.busqueda)
                .filter(JLabel.class::isInstance).map(JLabel.class::cast)
                .anyMatch(etiqueta -> etiqueta.getText().contains("todavía no tiene un historial"))));

        servicioAtencion.finalizar(servicioAtencion.asignar(1, episodio.id()), "Caso ficticio", "Receta ficticia");
        esperar(() -> enEdt(() -> vistas.tabla.getRowCount() == 0 && componentes(vistas.busqueda)
                .filter(JTable.class::isInstance).map(JTable.class::cast)
                .anyMatch(historial -> "Receta ficticia".equals(historial.getValueAt(0, 3)))));
        assertEquals(0, cambiosCola.poll(5, TimeUnit.SECONDS));
        assertTrue(enEdt.get());
        assertFalse(enEdt(() -> botonAtender(vistas.cola).isEnabled()));
    }

    @Test
    void usaElTipoSeleccionadoEnAdmisionYExpediente() throws Exception {
        var base = new BaseSQLite(temporal.resolve("identidad.sqlite"));
        var pacientes = new PacientesSQLite(base);
        var triajeSql = new TriajeSQLite(base);
        var eventos = new EventosTriaje();
        var reloj = Clock.fixed(Instant.parse("2026-11-26T18:30:00Z"), ZoneOffset.UTC);
        var triaje = new ServicioTriaje(pacientes, triajeSql,
                referencia -> new ColaAtencionTreap(PrioridadTriaje.porUrgencia(referencia)), eventos, reloj);
        var servicioPacientes = new ServicioPacientes(pacientes, new AtencionesSQLite(base), triajeSql);
        triaje.registrar("Paciente", "DNI", "01/01/2000", "Domicilio", dni("00000001"), 301);
        triaje.registrar("Paciente", "Pasaporte", "21/05/2000", "Domicilio",
                new Documento(TipoDocumento.PASAPORTE, "00000001"), 301);
        var motivos = triaje.motivos();

        var vistas = enEdt(() -> {
            var ingreso = new PanelIngresarPaciente(motivos);
            var busqueda = new BuscarPacientes();
            new PacienteController(servicioPacientes, triaje, eventos, ingreso, busqueda);
            for (var vista : java.util.List.of(ingreso, busqueda)) {
                var tipo = buscar(vista, JComboBox.class);
                assertEquals(TipoDocumento.DNI, tipo.getSelectedItem());
                tipo.setSelectedItem(TipoDocumento.PASAPORTE);
                var numero = buscar(vista, JTextField.class);
                numero.setText("00000001");
                numero.postActionEvent();
            }
            return new ConsultaIdentidad(ingreso, busqueda);
        });
        esperar(() -> enEdt(() -> componentes(vistas.ingreso).filter(JTextField.class::isInstance)
                .map(JTextField.class::cast).anyMatch(campo -> "21/05/2000".equals(campo.getText()))));
        esperar(() -> enEdt(() -> componentes(vistas.busqueda).filter(JTextArea.class::isInstance)
                .map(JTextArea.class::cast).anyMatch(campo -> campo.getText().contains("21/05/2000"))));
    }

    private record ConsultaIdentidad(PanelIngresarPaciente ingreso, BuscarPacientes busqueda) {}

    private record Vistas(ListaPacientes cola, BuscarPacientes busqueda, JTable tabla) {}

    private static <T> T enEdt(Callable<T> tarea) throws Exception {
        var resultado = new FutureTask<>(tarea);
        SwingUtilities.invokeAndWait(resultado);
        return resultado.get();
    }

    private static JButton botonAtender(ListaPacientes cola) {
        return componentes(cola).filter(JButton.class::isInstance).map(JButton.class::cast)
                .filter(boton -> "Atender al primero".equals(boton.getText())).findFirst().orElseThrow();
    }

    private static <T> T buscar(Container padre, Class<T> tipo) {
        return componentes(padre).filter(tipo::isInstance).map(tipo::cast).findFirst().orElseThrow();
    }

    private static Stream<Component> componentes(Component componente) {
        if (componente instanceof Container padre) {
            return Stream.concat(Stream.of(componente), Arrays.stream(padre.getComponents())
                    .flatMap(ControladoresSwingTest::componentes));
        }
        return Stream.of(componente);
    }

    private static void esperar(Callable<Boolean> condicion) throws Exception {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!condicion.call()) {
            assertTrue(System.nanoTime() < limite, "La vista no cambió en cinco segundos.");
            Thread.sleep(25);
        }
    }
}
