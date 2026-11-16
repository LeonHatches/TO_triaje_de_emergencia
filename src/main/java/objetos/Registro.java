package objetos;

import excepciones.OperacionInvalidaException;
import java.time.LocalDateTime;

public record Registro(PacienteTriaje episodio, LocalDateTime inicio, LocalDateTime fin,
                       String enfermedad, String receta) {
    public Registro {
        Validacion.requerido(episodio, "Selecciona un episodio para registrar la atención.");
        Validacion.requerido(inicio, "La atención requiere una fecha de inicio.");
        Validacion.requerido(fin, "La atención requiere una fecha de finalización.");
        if (inicio.isBefore(episodio.llegada()) || fin.isBefore(inicio)) {
            throw new OperacionInvalidaException("Las fechas de la atención deben respetar el orden de llegada, inicio y fin.");
        }
        enfermedad = Validacion.texto(enfermedad, "Afección médica");
        receta = Validacion.texto(receta, "Receta");
    }
}
