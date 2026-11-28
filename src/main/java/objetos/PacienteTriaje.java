package objetos;

import excepciones.OperacionInvalidaException;
import java.time.LocalDateTime;

public record PacienteTriaje(long id, Paciente paciente, Motivo motivo, int triaje, int prioridad,
                             LocalDateTime llegada, Estado estado, LocalDateTime evaluado) {
    public enum Estado { EN_ESPERA, EN_ATENCION, ATENDIDO }

    public PacienteTriaje(long id, Paciente paciente, Motivo motivo, int triaje, int prioridad,
                          LocalDateTime llegada, Estado estado) {
        this(id, paciente, motivo, triaje, prioridad, llegada, estado, llegada);
    }

    public PacienteTriaje {
        if (id <= 0 || triaje < 1 || triaje > 5 || prioridad <= 0) {
            throw new OperacionInvalidaException("El episodio tiene una identificación o clasificación inválida.");
        }
        Validacion.requerido(paciente, "El episodio requiere un paciente.");
        Validacion.requerido(motivo, "El episodio requiere un motivo.");
        Validacion.requerido(llegada, "El episodio requiere una fecha de llegada.");
        Validacion.requerido(estado, "El episodio requiere un estado.");
        Validacion.requerido(evaluado, "El episodio requiere una fecha de evaluación.");
        if (evaluado.isBefore(llegada)) {
            throw new OperacionInvalidaException("La evaluación no puede ser anterior a la llegada.");
        }
    }
}
