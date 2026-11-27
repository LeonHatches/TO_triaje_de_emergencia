package controlador;

import interfaz.Dialogos;
import interfaz.Monitoreo;
import java.awt.event.HierarchyEvent;
import javax.swing.Timer;
import servicio.EventosTriaje;
import servicio.ServicioTriaje;

public final class MonitoreoController {
    private final ServicioTriaje triaje;
    private final Monitoreo vista;
    private long solicitud;

    public MonitoreoController(ServicioTriaje triaje, EventosTriaje eventos, Monitoreo vista) {
        this.triaje = triaje;
        this.vista = vista;
        var temporizador = new Timer(30_000, e -> actualizar());
        vista.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) == 0) return;
            if (vista.isShowing()) {
                actualizar();
                temporizador.start();
            } else {
                temporizador.stop();
            }
        });
        vista.alConfigurar(this::configurar);
        eventos.suscribir(evento -> EjecutorSwing.enEdt(() -> {
            if (vista.isShowing()) actualizar();
        }));
    }

    private void actualizar() {
        long actual = ++solicitud;
        EjecutorSwing.ejecutar(triaje::monitoreo, resumen -> {
            if (solicitud == actual) vista.mostrar(resumen);
        }, mensaje -> {
            if (solicitud == actual && vista.isShowing()) Dialogos.advertir(vista, mensaje);
        });
    }

    private void configurar() {
        EjecutorSwing.ejecutar(triaje::intervalos, actuales -> vista.pedirIntervalos(actuales).ifPresent(minutos ->
                EjecutorSwing.ejecutar(() -> {
                    triaje.guardarIntervalos(minutos);
                    return null;
                }, ignorado -> {}, mensaje -> Dialogos.advertir(vista, mensaje))),
                mensaje -> Dialogos.advertir(vista, mensaje));
    }
}
