package app;

import controlador.AtencionController;
import controlador.MonitoreoController;
import controlador.PacienteController;
import controlador.SimuladorController;
import controlador.TriajeController;
import excepciones.PersistenciaException;
import interfaz.BuscarPacientes;
import interfaz.Dialogos;
import interfaz.ListaPacientes;
import interfaz.Monitoreo;
import interfaz.PanelIngresarPaciente;
import interfaz.PantallaBienvenida;
import interfaz.PuestosAtencion;
import interfaz.Simulador;
import interfaz.TemaVisual;
import interfaz.VentanaPrincipal;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import persistencia.AtencionesSQLite;
import persistencia.BaseSQLite;
import persistencia.PacientesSQLite;
import persistencia.TriajeSQLite;
import servicio.ColaAtencionTreap;
import servicio.EventosTriaje;
import servicio.PrioridadTriaje;
import servicio.ServicioAtencion;
import servicio.ServicioPacientes;
import servicio.ServicioSimulacion;
import servicio.ServicioTriaje;

public final class Aplicacion {
    private static final Logger LOG = Logger.getLogger(Aplicacion.class.getName());

    private Aplicacion() {
    }

    public static void main(String[] args) {
        try {
            Path predeterminada = Path.of(System.getProperty("user.home"), ".sistema-triaje", "triaje.sqlite");
            var base = new BaseSQLite(Path.of(System.getProperty("triaje.db", predeterminada.toString())));
            var pacientes = new PacientesSQLite(base);
            var atenciones = new AtencionesSQLite(base);
            var eventos = new EventosTriaje();
            var reloj = Clock.systemDefaultZone();
            var datosTriaje = new TriajeSQLite(base);
            var servicioPacientes = new ServicioPacientes(pacientes, atenciones, datosTriaje);
            var servicioTriaje = new ServicioTriaje(pacientes, datosTriaje,
                    referencia -> new ColaAtencionTreap(PrioridadTriaje.porUrgencia(referencia)), eventos, reloj);
            var servicioAtencion = new ServicioAtencion(atenciones, eventos, reloj);
            var motivos = servicioTriaje.motivos();

            SwingUtilities.invokeLater(() -> {
                TemaVisual.instalar();
                var bienvenida = new PantallaBienvenida(() -> {
                    var ingreso = new PanelIngresarPaciente(motivos);
                    var lista = new ListaPacientes(motivos);
                    var busqueda = new BuscarPacientes();
                    var monitoreo = new Monitoreo();
                    var puestos = new PuestosAtencion();
                    var simulador = new Simulador();
                    var ventana = new VentanaPrincipal(monitoreo, ingreso, lista, puestos, busqueda, simulador);
                    new SimuladorController(new ServicioSimulacion(motivos), simulador);
                    new MonitoreoController(servicioTriaje, eventos, monitoreo);
                    new PacienteController(servicioPacientes, servicioTriaje, eventos, ingreso, busqueda);
                    var controladorAtencion = new AtencionController(servicioAtencion, servicioTriaje, eventos, ventana, puestos);
                    var controladorTriaje = new TriajeController(servicioTriaje, eventos, lista,
                            controladorAtencion::asignarDesdeCola, ventana::mostrarCantidadEnCola);
                    ventana.alMostrarCola(controladorTriaje::actualizar);
                    ventana.setVisible(true);
                    controladorTriaje.actualizar();
                });
                bienvenida.setVisible(true);
            });
        } catch (PersistenciaException | InvalidPathException ex) {
            LOG.log(Level.SEVERE, "Falló la inicialización del sistema.", ex);
            SwingUtilities.invokeLater(() -> {
                TemaVisual.instalar();
                Dialogos.error(null, "No se pudo abrir el sistema",
                        "No se pudo abrir la base de datos local. Comprueba la ruta y sus permisos de escritura.");
            });
        }
    }
}
