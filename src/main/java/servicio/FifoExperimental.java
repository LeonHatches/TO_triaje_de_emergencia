package servicio;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.Objects;
import objetos.PacienteTriaje;

/** Alternativa experimental del simulador, sin participación en la cola operativa. */
public final class FifoExperimental implements EstrategiaOrdenAtencion {
    @Override
    public String nombre() { return "FIFO experimental"; }

    @Override
    public Comparator<PacienteTriaje> comparador(LocalDateTime referencia) {
        Objects.requireNonNull(referencia);
        return Comparator.comparing(PacienteTriaje::llegada).thenComparingLong(PacienteTriaje::id);
    }

    @Override
    public String toString() { return nombre(); }
}
