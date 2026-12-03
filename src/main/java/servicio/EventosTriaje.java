package servicio;

import objetos.Paciente.Documento;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class EventosTriaje {
    public enum Tipo {
        PACIENTE_REGISTRADO, PACIENTE_ACTUALIZADO, EPISODIO_ENCOLADO, EPISODIO_REEVALUADO, INTERVALOS_ACTUALIZADOS,
        PUESTOS_ACTUALIZADOS, ATENCION_ASIGNADA, ATENCION_FINALIZADA
    }
    public record Evento(Tipo tipo, Documento documento) {}

    private static final Logger LOG = Logger.getLogger(EventosTriaje.class.getName());
    private final CopyOnWriteArrayList<Consumer<? super Evento>> observadores = new CopyOnWriteArrayList<>();

    public void suscribir(Consumer<? super Evento> observador) {
        observadores.add(Objects.requireNonNull(observador));
    }

    void publicar(Tipo tipo, Documento documento) {
        var evento = new Evento(tipo, documento);
        for (var observador : observadores) {
            try {
                observador.accept(evento);
            } catch (RuntimeException ex) {
                // Un fallo de notificación no cambia el resultado de una transacción confirmada.
                LOG.log(Level.WARNING, "Falló un observador de triaje.", ex);
            }
        }
    }
}
