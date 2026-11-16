package objetos;

import excepciones.OperacionInvalidaException;

public record Motivo(int codigo, String descripcion, int triaje, int prioridad) {
    public Motivo {
        descripcion = Validacion.texto(descripcion, "Motivo");
        if (codigo <= 0 || triaje < 1 || triaje > 5 || prioridad <= 0) {
            throw new OperacionInvalidaException("El motivo tiene una clasificación inválida.");
        }
    }
}
