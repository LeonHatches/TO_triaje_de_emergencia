package controlador;

import excepciones.OperacionInvalidaException;
import interfaz.AtencionPaciente;
import interfaz.Dialogos;
import interfaz.PuestosAtencion;
import interfaz.VentanaPrincipal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.JOptionPane;
import objetos.PacienteTriaje;
import objetos.Diagnostico;
import objetos.PuestoAtencion;
import servicio.EventosTriaje;
import servicio.ServicioAtencion;
import servicio.ServicioTriaje;

public final class AtencionController {
    private final ServicioAtencion atenciones;
    private final ServicioTriaje triaje;
    private final VentanaPrincipal ventana;
    private final PuestosAtencion vista;
    private final Map<Long, AtencionPaciente> formularios = new HashMap<>();
    private long solicitud;

    public AtencionController(ServicioAtencion atenciones, ServicioTriaje triaje, EventosTriaje eventos,
                             VentanaPrincipal ventana, PuestosAtencion vista) {
        this.atenciones = atenciones;
        this.triaje = triaje;
        this.ventana = ventana;
        this.vista = vista;
        vista.alAbrir(this::abrirDesdePuestos);
        vista.alConfigurar(this::configurar);
        ventana.alMostrarPuestos(this::actualizar);
        eventos.suscribir(evento -> {
            switch (evento.tipo()) {
                case ATENCION_ASIGNADA, ATENCION_FINALIZADA, PUESTOS_ACTUALIZADOS -> EjecutorSwing.enEdt(() -> {
                    if (vista.isShowing()) actualizar();
                });
                default -> { }
            }
        });
    }

    public void asignarDesdeCola(PacienteTriaje episodio) {
        EjecutorSwing.ejecutar(atenciones::puestos, puestos -> {
            var libres = puestos.stream().filter(p -> !p.ocupado()).map(PuestoAtencion::numero).toArray(Integer[]::new);
            if (libres.length == 0) {
                Dialogos.advertir(ventana, "Todos los puestos están ocupados.");
                ventana.mostrarPuestos();
                return;
            }
            var paciente = episodio.paciente();
            Integer puesto = (Integer) JOptionPane.showInputDialog(ventana,
                    "Puesto para " + paciente.getNombre() + " " + paciente.getApellidos(),
                    "Asignar la primera visita", JOptionPane.PLAIN_MESSAGE, null, libres, libres[0]);
            if (puesto != null) asignar(puesto, episodio.id());
        }, this::mostrarError);
    }

    private void actualizar() {
        long actual = ++solicitud;
        EjecutorSwing.ejecutar(atenciones::puestos, puestos -> {
            if (solicitud == actual) vista.mostrar(puestos);
        }, mensaje -> {
            if (solicitud == actual && vista.isShowing()) Dialogos.advertir(vista, mensaje);
        });
    }

    private void abrirDesdePuestos(PuestoAtencion puesto) {
        if (puesto.ocupado()) {
            vista.mostrarOcupado(true);
            EjecutorSwing.ejecutar(() -> atenciones.reanudar(puesto.numero(), puesto.episodio().id()),
                    this::mostrar, this::mostrarError);
            return;
        }
        vista.mostrarOcupado(true);
        EjecutorSwing.ejecutar(() -> triaje.pendientes().stream().findFirst()
                .orElseThrow(() -> new OperacionInvalidaException("No hay pacientes en espera.")), episodio -> {
            var paciente = episodio.paciente();
            String pregunta = "¿Asignar a " + paciente.getNombre() + " " + paciente.getApellidos()
                    + " (T" + episodio.triaje() + ") al puesto " + puesto.numero() + "?";
            if (JOptionPane.showConfirmDialog(vista, pregunta, "Asignar al primero",
                    JOptionPane.YES_NO_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.YES_OPTION) {
                asignar(puesto.numero(), episodio.id());
            } else {
                vista.mostrarOcupado(false);
            }
        }, this::mostrarError);
    }

    private void asignar(int puesto, long id) {
        vista.mostrarOcupado(true);
        EjecutorSwing.ejecutar(() -> atenciones.asignar(puesto, id), this::mostrar, mensaje -> {
            ventana.refrescarCola();
            mostrarError(mensaje);
        });
    }

    private void configurar() {
        vista.mostrarOcupado(true);
        EjecutorSwing.ejecutar(atenciones::puestos, puestos -> {
            var cantidad = vista.pedirCantidad(puestos.size());
            if (cantidad.isEmpty()) {
                vista.mostrarOcupado(false);
                return;
            }
            EjecutorSwing.ejecutar(() -> {
                atenciones.configurarPuestos(cantidad.getAsInt());
                return null;
            }, ignorado -> {
                vista.mostrarOcupado(false);
                actualizar();
            }, this::mostrarError);
        }, this::mostrarError);
    }

    private void mostrar(PuestoAtencion asignacion) {
        vista.mostrarOcupado(false);
        var episodio = asignacion.episodio();
        var panel = formularios.computeIfAbsent(episodio.id(), id -> {
            var nuevo = new AtencionPaciente(episodio, asignacion.numero(), asignacion.inicio().toLocalDate());
            nuevo.alRetroceder(ventana::mostrarPuestos);
            nuevo.alGuardar((diagnosticos, receta) -> guardar(nuevo, asignacion, diagnosticos, receta));
            return nuevo;
        });
        ventana.mostrarAtencion(panel);
    }

    private void guardar(AtencionPaciente panel, PuestoAtencion asignacion, List<Diagnostico> diagnosticos, String receta) {
        boolean faltaAfeccion = diagnosticos.isEmpty();
        boolean faltaReceta = receta.isBlank();
        panel.mostrarValidacion(faltaAfeccion, faltaReceta);
        if (faltaAfeccion || faltaReceta) return;

        panel.mostrarGuardando(true);
        EjecutorSwing.ejecutar(() -> {
            atenciones.finalizar(asignacion, diagnosticos, receta);
            return null;
        }, ignorado -> {
            formularios.remove(asignacion.episodio().id());
            if (panel.isShowing()) ventana.mostrarPuestos();
            Dialogos.informar(ventana, "Atención guardada. El puesto quedó disponible.");
        }, mensaje -> {
            panel.mostrarGuardando(false);
            Dialogos.error(ventana, "No se pudo guardar la atención", mensaje + " Lo escrito se conservó.");
        });
    }

    private void mostrarError(String mensaje) {
        vista.mostrarOcupado(false);
        if (vista.isShowing()) actualizar();
        Dialogos.advertir(ventana, mensaje);
    }
}
