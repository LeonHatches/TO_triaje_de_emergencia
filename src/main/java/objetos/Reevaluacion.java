package objetos;

import excepciones.OperacionInvalidaException;
import java.time.LocalDateTime;

public record Reevaluacion(long episodioId, int nivelAnterior, int prioridadAnterior,
                           int nivelNuevo, int prioridadNueva, LocalDateTime fecha, String motivo) {
    public Reevaluacion {
        validarClasificacion(nivelAnterior, prioridadAnterior);
        validarClasificacion(nivelNuevo, prioridadNueva);
        Validacion.requerido(fecha, "La reevaluación requiere una fecha.");
        motivo = Validacion.texto(motivo, "Motivo de reevaluación");
    }

    public static void validarClasificacion(int nivel, int prioridad) {
        if (nivel < 1 || nivel > 5 || prioridad < 1) {
            throw new OperacionInvalidaException("Selecciona un nivel de triaje entre 1 y 5 y una prioridad positiva.");
        }
    }
}
