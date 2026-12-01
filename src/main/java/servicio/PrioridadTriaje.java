package servicio;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import objetos.PacienteTriaje;

public final class PrioridadTriaje {
    public static final Comparator<PacienteTriaje> POR_URGENCIA =
            Comparator.comparingInt(PacienteTriaje::triaje)
                    .thenComparingInt(PacienteTriaje::prioridad)
                    .thenComparing(PacienteTriaje::llegada)
                    .thenComparingLong(PacienteTriaje::id);

    public static final int INTERVALO_AGING_MINUTOS = 20;

    private PrioridadTriaje() {
    }

    public static Comparator<PacienteTriaje> porUrgencia(LocalDateTime referencia) {
        return Comparator.comparingInt(PacienteTriaje::triaje)
                .thenComparingInt(episodio -> prioridadEfectiva(episodio, referencia))
                .thenComparing(PacienteTriaje::llegada)
                .thenComparingLong(PacienteTriaje::id);
    }

    public static int prioridadEfectiva(PacienteTriaje episodio, LocalDateTime referencia) {
        long espera = Math.max(0, Duration.between(episodio.llegada(), referencia).toMinutes());
        return (int) Math.max(1, episodio.prioridad() - espera / INTERVALO_AGING_MINUTOS);
    }
}
