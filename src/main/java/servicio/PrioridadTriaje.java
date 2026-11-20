package servicio;

import java.util.Comparator;
import objetos.PacienteTriaje;

public final class PrioridadTriaje {
    public static final Comparator<PacienteTriaje> POR_URGENCIA =
            Comparator.comparingInt(PacienteTriaje::triaje)
                    .thenComparingInt(PacienteTriaje::prioridad)
                    .thenComparing(PacienteTriaje::llegada)
                    .thenComparingLong(PacienteTriaje::id);

    private PrioridadTriaje() {
    }
}
