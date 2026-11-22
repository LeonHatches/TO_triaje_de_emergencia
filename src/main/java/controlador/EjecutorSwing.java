package controlador;

import excepciones.OperacionInvalidaException;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

final class EjecutorSwing {
    private static final Logger LOG = Logger.getLogger(EjecutorSwing.class.getName());

    private EjecutorSwing() {
    }

    static <T> void ejecutar(Callable<? extends T> comando, Consumer<? super T> exito, Consumer<String> error) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return comando.call();
            }

            @Override
            protected void done() {
                T resultado;
                try {
                    resultado = get();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    error.accept("La operación se interrumpió.");
                    return;
                } catch (ExecutionException ex) {
                    error.accept(mensaje(ex.getCause()));
                    return;
                }
                exito.accept(resultado);
            }
        }.execute();
    }

    static void enEdt(Runnable accion) {
        if (SwingUtilities.isEventDispatchThread()) {
            accion.run();
        } else {
            SwingUtilities.invokeLater(accion);
        }
    }

    private static String mensaje(Throwable causa) {
        if (causa instanceof OperacionInvalidaException invalida) {
            return invalida.getMessage();
        }
        LOG.log(Level.SEVERE, "Falló una operación de triaje.", causa);
        return "No se pudo completar la operación. Vuelve a intentarlo.";
    }
}
