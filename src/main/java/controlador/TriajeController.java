package controlador;

import interfaz.Dialogos;
import interfaz.ListaPacientes;
import java.util.function.Consumer;
import objetos.PacienteTriaje;
import servicio.EventosTriaje;
import servicio.ServicioTriaje;

public final class TriajeController {
    private final ServicioTriaje triaje;
    private final ListaPacientes vista;
    private final Consumer<PacienteTriaje> abrirAtencion;
    private long consultaCola;

    public TriajeController(ServicioTriaje triaje, EventosTriaje eventos, ListaPacientes vista,
                            Consumer<PacienteTriaje> abrirAtencion) {
        this.triaje = triaje;
        this.vista = vista;
        this.abrirAtencion = abrirAtencion;
        vista.alAtender(this::atender);
        eventos.suscribir(evento -> {
            if (evento.tipo() != EventosTriaje.Tipo.PACIENTE_REGISTRADO) {
                EjecutorSwing.enEdt(this::actualizar);
            }
        });
    }

    public void actualizar() {
        long solicitud = ++consultaCola;
        EjecutorSwing.ejecutar(triaje::pendientes, pendientes -> {
            if (solicitud == consultaCola) {
                vista.mostrarEpisodios(pendientes);
            }
        }, mensaje -> {
            if (solicitud == consultaCola) {
                Dialogos.advertir(vista, mensaje);
            }
        });
    }

    private void atender(long id) {
        vista.mostrarApertura(true);
        EjecutorSwing.ejecutar(() -> triaje.seleccionarSiguiente(id), episodio -> {
            vista.mostrarApertura(false);
            abrirAtencion.accept(episodio);
        }, mensaje -> {
            vista.mostrarApertura(false);
            actualizar();
            Dialogos.advertir(vista, mensaje);
        });
    }
}
