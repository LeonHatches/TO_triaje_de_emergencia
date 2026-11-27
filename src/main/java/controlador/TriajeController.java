package controlador;

import excepciones.OperacionInvalidaException;
import interfaz.Dialogos;
import interfaz.ListaPacientes;
import java.awt.event.HierarchyEvent;
import java.util.List;
import javax.swing.Timer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import objetos.PacienteTriaje;
import servicio.EventosTriaje;
import servicio.ServicioTriaje;

public final class TriajeController {
    private record Cola(List<PacienteTriaje> episodios, List<Integer> intervalos) {}
    private record Apertura(PacienteTriaje episodio, List<PacienteTriaje> colaActual) {}

    private final ServicioTriaje triaje;
    private final ListaPacientes vista;
    private final Consumer<PacienteTriaje> abrirAtencion;
    private final IntConsumer actualizarTotal;
    private List<PacienteTriaje> mostrados = List.of();
    private List<Integer> intervalos = List.of(0, 0, 0, 0, 0);
    private long consultaCola;
    private long primeroPorConfirmar = -1;

    public TriajeController(ServicioTriaje triaje, EventosTriaje eventos, ListaPacientes vista,
                            Consumer<PacienteTriaje> abrirAtencion) {
        this(triaje, eventos, vista, abrirAtencion, cantidad -> {});
    }

    public TriajeController(ServicioTriaje triaje, EventosTriaje eventos, ListaPacientes vista,
                            Consumer<PacienteTriaje> abrirAtencion, IntConsumer actualizarTotal) {
        this.triaje = triaje;
        this.vista = vista;
        this.abrirAtencion = abrirAtencion;
        this.actualizarTotal = actualizarTotal;
        vista.alAtender(id -> atender(id, primeroPorConfirmar == id));
        vista.alReevaluar(this::reevaluar);
        var temporizador = new Timer(30_000, e -> actualizarEspera());
        vista.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) == 0) return;
            if (vista.isShowing()) {
                actualizarEspera();
                temporizador.start();
            } else {
                temporizador.stop();
            }
        });
        eventos.suscribir(evento -> {
            if (evento.tipo() != EventosTriaje.Tipo.PACIENTE_REGISTRADO) {
                EjecutorSwing.enEdt(this::actualizar);
            }
        });
    }

    public void actualizar() {
        long solicitud = ++consultaCola;
        EjecutorSwing.ejecutar(() -> new Cola(triaje.pendientes(), triaje.intervalos()), cola -> {
            if (solicitud == consultaCola) {
                intervalos = cola.intervalos();
                actualizarEspera();
                mostrarCola(cola.episodios());
            }
        }, mensaje -> {
            if (solicitud == consultaCola) Dialogos.advertir(vista, mensaje);
        });
    }

    private void actualizarEspera() {
        vista.mostrarEspera(triaje.ahora(), intervalos);
    }

    private void reevaluar(PacienteTriaje episodio) {
        vista.pedirReevaluacion(episodio).ifPresent(cambio -> {
            vista.mostrarReevaluando(true);
            EjecutorSwing.ejecutar(() -> {
                triaje.reevaluar(episodio.id(), cambio.nivel(), cambio.prioridad(), cambio.motivo());
                return null;
            }, ignorado -> vista.mostrarReevaluando(false), mensaje -> {
                vista.mostrarReevaluando(false);
                Dialogos.advertir(vista, mensaje);
                actualizar();
            });
        });
    }

    private void mostrarCola(List<PacienteTriaje> pendientes) {
        long anterior = mostrados.isEmpty() ? -1 : mostrados.getFirst().id();
        long actual = pendientes.isEmpty() ? -1 : pendientes.getFirst().id();
        mostrados = pendientes;
        vista.mostrarEpisodios(pendientes);
        actualizarTotal.accept(pendientes.size());

        if (actual != anterior) {
            if (actual >= 0 && pendientes.stream().anyMatch(episodio -> episodio.id() == anterior)) {
                primeroPorConfirmar = actual;
                vista.mostrarCambio(pendientes.getFirst());
            } else {
                primeroPorConfirmar = -1;
                vista.ocultarCambio();
            }
        }
    }

    private void atender(long id, boolean confirmar) {
        vista.mostrarApertura(true);
        EjecutorSwing.ejecutar(() -> {
            try {
                return new Apertura(triaje.seleccionarSiguiente(id), null);
            } catch (OperacionInvalidaException ex) {
                return new Apertura(null, triaje.pendientes());
            }
        }, respuesta -> {
            vista.mostrarApertura(false);
            if (respuesta.episodio() != null) {
                if (confirmar) confirmarNuevaPrimera(respuesta.episodio());
                else {
                    primeroPorConfirmar = -1;
                    vista.ocultarCambio();
                    abrirAtencion.accept(respuesta.episodio());
                }
            } else {
                ++consultaCola;
                mostrarCola(respuesta.colaActual());
                if (respuesta.colaActual().isEmpty()) {
                    Dialogos.advertir(vista, "La cola cambió y ya no hay pacientes en espera.");
                } else {
                    confirmarNuevaPrimera(respuesta.colaActual().getFirst());
                }
            }
        }, mensaje -> {
            vista.mostrarApertura(false);
            actualizar();
            Dialogos.advertir(vista, mensaje);
        });
    }

    private void confirmarNuevaPrimera(PacienteTriaje nuevo) {
        if (Dialogos.confirmarCambio(vista, nuevo)) atender(nuevo.id(), false);
    }
}
