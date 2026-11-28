package controlador;

import excepciones.OperacionInvalidaException;
import interfaz.Dialogos;
import interfaz.Simulador;
import java.text.ParseException;
import servicio.ServicioSimulacion;

public final class SimuladorController {
    public SimuladorController(ServicioSimulacion simulacion, Simulador vista) {
        vista.alSimular(() -> {
            ServicioSimulacion.Configuracion configuracion;
            try {
                configuracion = vista.configuracion();
            } catch (ParseException ex) {
                Dialogos.advertir(vista, "Introduce números enteros dentro de los rangos de cada campo.");
                return;
            } catch (OperacionInvalidaException ex) {
                Dialogos.advertir(vista, ex.getMessage());
                return;
            }
            vista.mostrarOcupado(true);
            EjecutorSwing.ejecutar(() -> simulacion.comparar(configuracion), resultado -> {
                vista.mostrar(resultado);
                vista.mostrarOcupado(false);
            }, mensaje -> {
                vista.mostrarOcupado(false);
                Dialogos.advertir(vista, mensaje);
            });
        });
    }
}
